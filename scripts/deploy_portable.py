from __future__ import annotations

import argparse
import hashlib
import json
import logging
import shutil
import subprocess
import sys
from dataclasses import asdict, dataclass
from datetime import datetime
from pathlib import Path
from typing import Final, TypedDict, cast

from portable_office_tools import OFFICE_PACKAGES, OfficePackage
from portable_tool_probes import verify_tool_probes

ROOT: Final[Path] = Path(__file__).resolve().parents[1]
RELEASE: Final[Path] = ROOT / "client" / "release"
LOG_FILE: Final[Path] = ROOT / "logs" / "deploy-portable.log"
DELIVERY_DIRECTORY: Final[str] = "dongclaw"


@dataclass(frozen=True)
class VolumeIdentity:
    drive_type: int
    serial_number: str
    label: str
    file_system: str
    free_bytes: int

    @property
    def fingerprint(self) -> str:
        raw = f"{self.drive_type}|{self.serial_number.upper()}"
        return hashlib.sha256(raw.encode("utf-8")).hexdigest()


@dataclass(frozen=True)
class DeliveryManifest:
    artifact: str
    sha256: str
    size_bytes: int
    copied_at: str
    volume_label: str
    volume_file_system: str
    volume_fingerprint_sha256: str
    python_version: str
    ripgrep_version: str
    tool_tree_sha256: str
    tool_file_count: int
    office_packages: tuple[OfficePackage, ...]
    tool_guide_sha256: str
    license_file: str
    license_sha256: str


@dataclass(frozen=True)
class ToolFile:
    path: str
    sha256: str
    size_bytes: int


@dataclass(frozen=True)
class ToolManifest:
    tree_sha256: str
    files: tuple[ToolFile, ...]


class VolumeRecord(TypedDict):
    DriveType: int
    VolumeSerialNumber: str | None
    VolumeName: str | None
    FileSystem: str | None
    FreeSpace: int | None


def logger() -> logging.Logger:
    LOG_FILE.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.deploy-portable")
    result.setLevel(logging.INFO)
    if result.handlers:
        return result
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_FILE, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = logger()


def digest(path: Path) -> str:
    value = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def write_license(directory: Path, identity: VolumeIdentity) -> Path:
    license_id = f"DCUSB-{identity.fingerprint[:20].upper()}"
    issued_at = datetime.now().astimezone().isoformat(timespec="seconds")
    canonical = (
        "DONGCLAW-LICENSE-V1\n"
        f"license_id={license_id}\n"
        f"volume_fingerprint_sha256={identity.fingerprint}\n"
        f"issued_at={issued_at}\n"
    )
    checksum = hashlib.sha256(canonical.encode("utf-8")).hexdigest()
    path = directory / "license.key"
    path.write_text(
        canonical + f"checksum_sha256={checksum}\n",
        encoding="utf-8",
    )
    return path


def source_artifact() -> Path:
    artifacts = sorted(RELEASE.glob("dongclaw-*-windows-portable.exe"))
    if not artifacts:
        raise RuntimeError(f"没有找到 Portable EXE：{RELEASE}")
    artifact = artifacts[-1]
    if artifact.stat().st_size < 50 * 1024 * 1024:
        raise RuntimeError(f"Portable EXE 大小异常：{artifact}")
    return artifact


def tool_manifest(directory: Path) -> ToolManifest:
    if not directory.is_dir():
        raise RuntimeError(f"缺少便携工具目录：{directory}")
    files = tuple(
        ToolFile(path.relative_to(directory).as_posix(), digest(path), path.stat().st_size)
        for path in sorted(directory.rglob("*"))
        if path.is_file() and not is_mutable_python_cache(path, directory)
    )
    if not files:
        raise RuntimeError("便携工具目录为空")
    combined = hashlib.sha256()
    for entry in files:
        combined.update(
            f"{entry.path}\0{entry.sha256}\0{entry.size_bytes}\n".encode("utf-8"))
    return ToolManifest(combined.hexdigest(), files)


def is_mutable_python_cache(path: Path, directory: Path) -> bool:
    relative = path.relative_to(directory)
    return path.suffix.lower() in {".pyc", ".pyo"} or "__pycache__" in relative.parts


def copy_tools(source: Path, target: Path, replace: bool) -> ToolManifest:
    source_manifest = tool_manifest(source)
    if target.exists() and tool_manifest(target).tree_sha256 == source_manifest.tree_sha256:
        return source_manifest
    if target.exists() and not replace:
        raise RuntimeError(f"目标已存在不同工具版本，使用 --replace 明确允许覆盖：{target}")
    delivery_root = target.parent.resolve()
    resolved_target = target.resolve()
    if resolved_target.parent != delivery_root or target.name != "tools":
        raise RuntimeError(f"工具目标目录越界：{resolved_target}")
    staging = delivery_root / "tools.copying"
    if staging.exists():
        shutil.rmtree(staging)
    shutil.copytree(source, staging)
    staged_manifest = tool_manifest(staging)
    if staged_manifest.tree_sha256 != source_manifest.tree_sha256:
        shutil.rmtree(staging)
        raise RuntimeError("复制后的工具目录 SHA-256 不一致")
    if target.exists():
        shutil.rmtree(target)
    staging.replace(target)
    return source_manifest


def volume_identity(root: Path) -> VolumeIdentity:
    drive = root.drive.upper()
    if not drive:
        raise RuntimeError(f"目标不是 Windows 卷根目录：{root}")
    command = (
        "$d=Get-CimInstance Win32_LogicalDisk -Filter \"DeviceID='"
        + drive
        + "'\";if($null -eq $d){exit 2};"
        "$d|Select-Object DriveType,VolumeSerialNumber,VolumeName,FileSystem,FreeSpace|"
        "ConvertTo-Json -Compress"
    )
    result = subprocess.run(
        ["powershell.exe", "-NoProfile", "-NonInteractive", "-Command", command],
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if result.returncode != 0:
        raise RuntimeError(f"读取目标卷失败：{drive}，{result.stderr.strip()}")
    value = cast(VolumeRecord, json.loads(result.stdout))
    serial = str(value.get("VolumeSerialNumber") or "").strip().upper()
    if not serial:
        raise RuntimeError(f"目标卷没有可用序列号：{drive}")
    return VolumeIdentity(
        drive_type=int(value["DriveType"]),
        serial_number=serial,
        label=str(value.get("VolumeName") or ""),
        file_system=str(value.get("FileSystem") or ""),
        free_bytes=int(value.get("FreeSpace") or 0),
    )


def deploy(target_root: Path, replace: bool) -> Path:
    resolved_root = target_root.resolve()
    if resolved_root != Path(resolved_root.anchor):
        raise RuntimeError(f"目标必须是明确的卷根目录，例如 H:\\：{resolved_root}")
    identity = volume_identity(resolved_root)
    artifact = source_artifact()
    source_tools = ROOT / "client" / "runtime" / "tools"
    tools_bytes = sum(path.stat().st_size for path in source_tools.rglob("*") if path.is_file())
    if identity.free_bytes < artifact.stat().st_size + tools_bytes + 512 * 1024 * 1024:
        raise RuntimeError("目标卷剩余空间不足，至少需保留额外 512 MiB")

    target_directory = resolved_root / DELIVERY_DIRECTORY
    target_directory.mkdir(parents=False, exist_ok=True)
    target = target_directory / artifact.name
    source_hash = digest(artifact)
    if target.exists() and digest(target) != source_hash and not replace:
        raise RuntimeError(f"目标已存在不同版本，使用 --replace 明确允许覆盖：{target}")
    if not target.exists() or digest(target) != source_hash:
        temporary = target.with_suffix(target.suffix + ".copying")
        shutil.copy2(artifact, temporary)
        if digest(temporary) != source_hash:
            temporary.unlink(missing_ok=True)
            raise RuntimeError("复制后的临时文件 SHA-256 不一致")
        temporary.replace(target)
    if digest(target) != source_hash:
        raise RuntimeError("U 盘交付文件 SHA-256 校验失败")

    deployed_tools = target_directory / "tools"
    tools = copy_tools(source_tools, deployed_tools, replace)
    probe_results = verify_tool_probes(deployed_tools)
    LOGGER.info("U 盘工具实际运行探针通过：%s", "、".join(
        result.probe.label for result in probe_results))
    (target_directory / "tools-manifest.json").write_text(
        json.dumps(asdict(tools), ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    guide_source = ROOT / "docs" / "客户端前端" / "U盘便携工具说明.md"
    guide_target = target_directory / "工具说明.md"
    shutil.copy2(guide_source, guide_target)
    license_path = target_directory / "license.key"
    if license_path.is_file():
        LOGGER.info("保留现有 U 盘授权文件：%s", license_path)
    else:
        license_path = write_license(target_directory, identity)

    manifest = DeliveryManifest(
        artifact=target.name,
        sha256=source_hash,
        size_bytes=target.stat().st_size,
        copied_at=datetime.now().astimezone().isoformat(timespec="seconds"),
        volume_label=identity.label,
        volume_file_system=identity.file_system,
        volume_fingerprint_sha256=identity.fingerprint,
        python_version="3.12.10",
        ripgrep_version="14.1.1",
        tool_tree_sha256=tools.tree_sha256,
        tool_file_count=len(tools.files),
        office_packages=OFFICE_PACKAGES,
        tool_guide_sha256=digest(guide_target),
        license_file=license_path.name,
        license_sha256=digest(license_path),
    )
    manifest_path = target_directory / "delivery-manifest.json"
    manifest_path.write_text(
        json.dumps(asdict(manifest), ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    LOGGER.info("Portable EXE 已复制并校验：%s", target)
    LOGGER.info("目标卷：%s，类型=%s，文件系统=%s", identity.label, identity.drive_type,
                identity.file_system)
    LOGGER.info("SHA-256：%s", source_hash)
    LOGGER.info("便携工具已复制并校验：%s，共 %s 个文件", deployed_tools, len(tools.files))
    LOGGER.info("U 盘授权文件已就绪：%s", license_path)
    return target


def copy_verified(source: Path, target: Path, replace: bool) -> Path:
    resolved_target = target.resolve()
    if resolved_target.suffix.lower() != ".exe" or not resolved_target.parent.is_dir():
        raise RuntimeError(f"附加副本必须是已存在目录中的 EXE 完整路径：{resolved_target}")
    source_hash = digest(source)
    if resolved_target.exists() and digest(resolved_target) != source_hash and not replace:
        raise RuntimeError(f"附加副本已存在不同版本，使用 --replace 明确允许覆盖：{resolved_target}")
    if not resolved_target.exists() or digest(resolved_target) != source_hash:
        temporary = resolved_target.with_suffix(resolved_target.suffix + ".copying")
        shutil.copy2(source, temporary)
        if digest(temporary) != source_hash:
            temporary.unlink(missing_ok=True)
            raise RuntimeError("附加副本 SHA-256 校验失败")
        temporary.replace(resolved_target)
    LOGGER.info("Portable EXE 附加副本已复制并校验：%s", resolved_target)
    return resolved_target


def main() -> int:
    parser = argparse.ArgumentParser(description="把已校验 Portable EXE 安全复制到指定 U 盘")
    parser.add_argument("--target-root", required=True, type=Path, help="目标卷根目录，例如 H:\\")
    parser.add_argument("--replace", action="store_true", help="允许覆盖目标中的不同版本")
    parser.add_argument("--copy-to", type=Path, help="可选的第二份 EXE 完整路径，例如桌面路径")
    arguments = parser.parse_args()
    try:
        deployed = deploy(arguments.target_root, arguments.replace)
        if arguments.copy_to is not None:
            copy_verified(deployed, arguments.copy_to, arguments.replace)
        return 0
    except Exception as error:
        LOGGER.exception("Portable EXE 部署失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
