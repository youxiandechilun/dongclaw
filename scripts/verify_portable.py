from __future__ import annotations

import argparse
import hashlib
import json
import logging
import shutil
import subprocess
import urllib.request
from dataclasses import dataclass
from pathlib import Path
from typing import Final, TypedDict, cast

from deploy_portable import digest, tool_manifest
from portable_tool_probes import ProbeResult, verify_tool_probes


ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_PATH: Final[Path] = ROOT / "logs" / "verify-portable.log"
LOCAL_KEYS: Final[tuple[str, ...]] = (
    "DEVICE_AUTHORIZATION", "PORTABLE_ROOT", "WORKSPACE_WRITABLE", "RESULT_STORAGE",
    "FREE_SPACE", "CLIENT_COMPONENTS", "FILE_INTEGRITY", "PYTHON_RUNTIME",
    "RIPGREP", "OFFICE_PYTHON_PACKAGES", "MEDIA_TOOLS", "TOOL_INTEGRITY",
)


class DeliveryData(TypedDict):
    artifact: str
    sha256: str
    size_bytes: int
    volume_fingerprint_sha256: str
    tool_tree_sha256: str
    tool_file_count: int
    license_file: str
    license_sha256: str
    tool_guide_sha256: str


class ApiItem(TypedDict):
    key: str
    state: str


class ApiReport(TypedDict):
    items: list[ApiItem]
    allPassed: bool


class ApiEnvelope(TypedDict):
    code: str
    data: ApiReport


class LocalResultPayload(TypedDict):
    key: str
    state: str
    technicalDetail: str


class SelfCheckPayload(TypedDict):
    deviceFingerprint: str
    localResults: list[LocalResultPayload]


@dataclass(frozen=True)
class LicenseData:
    license_id: str
    fingerprint: str
    issued_at: str


@dataclass(frozen=True)
class SelfCheckDetail:
    key: str
    state: str
    technical_detail: str

    def payload(self) -> LocalResultPayload:
        return {
            "key": self.key,
            "state": self.state,
            "technicalDetail": self.technical_detail,
        }


def logger() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.verify-portable")
    result.setLevel(logging.INFO)
    if result.handlers:
        return result
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = logger()


def parse_license(path: Path) -> LicenseData:
    lines = path.read_text(encoding="utf-8").replace("\r", "").strip().split("\n")
    prefixes = (
        "license_id=", "volume_fingerprint_sha256=", "issued_at=", "checksum_sha256=",
    )
    if len(lines) != 5 or lines[0] != "DONGCLAW-LICENSE-V1":
        raise RuntimeError("license.key 格式无效")
    if any(not lines[index + 1].startswith(prefix) for index, prefix in enumerate(prefixes)):
        raise RuntimeError("license.key 字段顺序或名称无效")
    canonical = "\n".join(lines[:4]) + "\n"
    actual_checksum = hashlib.sha256(canonical.encode("utf-8")).hexdigest()
    expected_checksum = lines[4][len(prefixes[3]):]
    if actual_checksum != expected_checksum:
        raise RuntimeError("license.key 校验和不一致")
    return LicenseData(
        license_id=lines[1][len(prefixes[0]):],
        fingerprint=lines[2][len(prefixes[1]):],
        issued_at=lines[3][len(prefixes[2]):],
    )


def portable_volume_fingerprint(python_executable: Path, drive_root: str) -> str:
    script = "\n".join((
        "import ctypes, hashlib, sys",
        "from ctypes import wintypes",
        "serial = wintypes.DWORD()",
        "maximum = wintypes.DWORD()",
        "flags = wintypes.DWORD()",
        "kernel32 = ctypes.WinDLL('kernel32', use_last_error=True)",
        "drive_type = int(kernel32.GetDriveTypeW(sys.argv[1]))",
        "ok = kernel32.GetVolumeInformationW(sys.argv[1], None, 0, ctypes.byref(serial), ctypes.byref(maximum), ctypes.byref(flags), None, 0)",
        "assert ok and drive_type >= 2",
        "raw = f'{drive_type}|{serial.value:08X}'",
        "print(hashlib.sha256(raw.encode('utf-8')).hexdigest())",
    ))
    return tool_output(python_executable, ("-I", "-B", "-c", script, drive_root))


def tool_output(executable: Path, arguments: tuple[str, ...]) -> str:
    result = subprocess.run(
        (str(executable), *arguments), check=True, capture_output=True, text=True,
        encoding="utf-8", errors="replace", timeout=20,
    )
    return (result.stdout or result.stderr).strip().splitlines()[0]


def post_self_check(
        api_base: str,
        fingerprint: str,
        details: tuple[SelfCheckDetail, ...]) -> ApiReport:
    payload: SelfCheckPayload = {
        "deviceFingerprint": fingerprint,
        "localResults": [detail.payload() for detail in details],
    }
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    request = urllib.request.Request(
        f"{api_base.rstrip('/')}/api/client/v1/boot/self-check",
        data=body, headers={"Content-Type": "application/json"}, method="POST",
    )
    with urllib.request.urlopen(request, timeout=15) as response:
        if response.status != 200:
            raise RuntimeError(f"自检接口返回 HTTP {response.status}")
        envelope = cast(ApiEnvelope, json.loads(response.read().decode("utf-8")))
    if envelope["code"] != "COMMON_SUCCESS":
        raise RuntimeError(f"自检接口业务码异常：{envelope['code']}")
    report = envelope["data"]
    keys = [item["key"] for item in report["items"]]
    expected_keys = [*LOCAL_KEYS, "NETWORK_SERVICE"]
    if keys != expected_keys:
        raise RuntimeError(f"自检返回项目或顺序异常：{keys}")
    if "ACCOUNT_SERVICE" in keys or "UNFINISHED_TASK_RECOVERY" in keys:
        raise RuntimeError("自检仍包含账号或未完成任务检查")
    if not report["allPassed"] or any(item["state"] not in ("PASSED", "SKIPPED") for item in report["items"]):
        raise RuntimeError(f"自检存在未通过项目：{report['items']}")
    return report


def verify(delivery_root: Path, api_base: str) -> None:
    delivery = delivery_root.resolve(strict=True)
    manifest = cast(DeliveryData, json.loads(
        (delivery / "delivery-manifest.json").read_text(encoding="utf-8")))
    license_path = delivery / "license.key"
    license_data = parse_license(license_path)
    python_executable = delivery / "tools" / "python" / "python.exe"
    volume_fingerprint = portable_volume_fingerprint(python_executable, delivery.anchor)
    if manifest["license_file"] != "license.key":
        raise RuntimeError("交付清单中的授权文件名不是 license.key")
    if license_data.fingerprint != volume_fingerprint or manifest["volume_fingerprint_sha256"] != volume_fingerprint:
        raise RuntimeError("license.key 或交付清单与当前 U 盘卷指纹不一致")
    if digest(license_path) != manifest["license_sha256"]:
        raise RuntimeError("license.key 摘要与交付清单不一致")

    executable = delivery / manifest["artifact"]
    if executable.stat().st_size != manifest["size_bytes"] or digest(executable) != manifest["sha256"]:
        raise RuntimeError("Portable EXE 摘要与交付清单不一致")
    guide = delivery / "工具说明.md"
    if digest(guide) != manifest["tool_guide_sha256"]:
        raise RuntimeError("U 盘工具说明摘要与交付清单不一致")
    tools = tool_manifest(delivery / "tools")
    if len(tools.files) != manifest["tool_file_count"] or tools.tree_sha256 != manifest["tool_tree_sha256"]:
        raise RuntimeError("U 盘工具目录与交付清单不一致")

    probe_results = verify_tool_probes(delivery / "tools")
    probe_details = _probe_details(probe_results)
    usage = shutil.disk_usage(delivery)
    workspace = delivery / "dongclaw-data" / "workspaces"
    workspace.mkdir(parents=True, exist_ok=True)
    probe = workspace / ".verify-write-probe"
    probe.write_text("dongclaw", encoding="utf-8")
    probe.unlink()
    results_directory = delivery / "dongclaw-data" / "results"
    results_directory.mkdir(parents=True, exist_ok=True)
    result_probe = results_directory / ".verify-result-index-probe.json"
    result_probe.write_text('{"status":"ok"}', encoding="utf-8")
    result_probe.unlink()

    detail_texts = (
        f"授权编号 {license_data.license_id}，签发时间 {license_data.issued_at}",
        f"便携根目录 {delivery}",
        f"可写目录 {workspace}",
        f"成果目录与本地索引可写：{results_directory}",
        f"{delivery.anchor} 可用 {usage.free / 1024 ** 3:.2f} GB",
        f"U 盘客户端 {executable}",
        f"已核验 U 盘客户端、license.key 与交付文件：{delivery}",
        probe_details["PYTHON_RUNTIME"],
        probe_details["RIPGREP"],
        probe_details["OFFICE_PYTHON_PACKAGES"],
        probe_details["MEDIA_TOOLS"],
        f"已核验 {len(tools.files)} 个 U 盘工具文件",
    )
    details = tuple(
        SelfCheckDetail(
            key=key,
            state="PASSED",
            technical_detail=detail,
        )
        for key, detail in zip(LOCAL_KEYS, detail_texts, strict=True)
    )
    report = post_self_check(api_base, volume_fingerprint, details)
    LOGGER.info("license.key 格式、校验和、卷绑定和交付摘要通过：%s", license_path)
    LOGGER.info("Portable EXE SHA-256 通过：%s", manifest["sha256"])
    LOGGER.info("U 盘客户端、license.key 与交付文件完整性通过：%s", delivery)
    LOGGER.info("U 盘工具完整性通过：%s 个文件", len(tools.files))
    LOGGER.info("U 盘工具实际运行探针通过：%s", "、".join(
        result.probe.label for result in probe_results))
    LOGGER.info("真实自检接口通过：%s 个项目，allPassed=%s", len(report["items"]), report["allPassed"])


def _probe_details(results: tuple[ProbeResult, ...]) -> dict[str, str]:
    grouped: dict[str, list[str]] = {key: [] for key in LOCAL_KEYS}
    for result in results:
        grouped[result.probe.local_check_key].append(
            f"{result.probe.label}：{result.probe.success_detail}（{result.first_line}）")
    required = ("PYTHON_RUNTIME", "RIPGREP", "OFFICE_PYTHON_PACKAGES", "MEDIA_TOOLS")
    missing = [key for key in required if not grouped[key]]
    if missing:
        raise RuntimeError(f"U 盘工具探针缺少自检分组：{missing}")
    return {key: "；".join(values) for key, values in grouped.items()}


def main() -> int:
    parser = argparse.ArgumentParser(description="验收 U 盘中的 dongclaw Portable 客户端")
    parser.add_argument("--delivery-root", required=True, type=Path)
    parser.add_argument("--api-base", default="http://127.0.0.1:18080")
    arguments = parser.parse_args()
    try:
        verify(arguments.delivery_root, arguments.api_base)
        return 0
    except Exception as error:
        LOGGER.exception("Portable 客户端验收失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
