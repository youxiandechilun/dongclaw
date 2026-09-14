from __future__ import annotations

import argparse
import hashlib
import json
import logging
import os
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path
from typing import Final, TypedDict, cast

from portable_office_tools import prepare_office_packages
from portable_tool_probes import verify_tool_probes

ROOT: Final[Path] = Path(__file__).resolve().parents[1]
CLIENT: Final[Path] = ROOT / "client"
DOWNLOADS: Final[Path] = ROOT / ".runtime" / "portable-downloads"
TOOLS: Final[Path] = CLIENT / "runtime" / "tools"
LOG_FILE: Final[Path] = ROOT / "logs" / "package-portable.log"

PYTHON_URL: Final[str] = "https://www.python.org/ftp/python/3.12.10/python-3.12.10-embed-amd64.zip"
PYTHON_SHA256: Final[str] = "4acbed6dd1c744b0376e3b1cf57ce906f9dc9e95e68824584c8099a63025a3c3"
RG_URL: Final[str] = "https://github.com/BurntSushi/ripgrep/releases/download/14.1.1/ripgrep-14.1.1-x86_64-pc-windows-msvc.zip"
RG_SHA256: Final[str] = "d0f534024c42afd6cb4d38907c25cd2b249b79bbe6cc1dbee8e3e37c2b6e25a1"
FFMPEG_URL: Final[str] = (
    "https://github.com/BtbN/FFmpeg-Builds/releases/download/"
    "autobuild-2026-08-17-13-05/"
    "ffmpeg-n8.1.2-44-g7c533d0f86-win64-lgpl-shared-8.1.zip"
)
FFMPEG_SHA256: Final[str] = "681b9ca6d8f9be1e01d8873ad16f8a632f8a22b9653f1044837de6d5979b0fd6"


class IntegrityEntry(TypedDict):
    path: str
    sha256: str


def logger() -> logging.Logger:
    LOG_FILE.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.package-portable")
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


def download(url: str, expected: str, filename: str) -> Path:
    DOWNLOADS.mkdir(parents=True, exist_ok=True)
    target = DOWNLOADS / filename
    if target.is_file() and digest(target) == expected:
        LOGGER.info("使用已校验缓存：%s", target)
        return target
    temporary = target.with_suffix(target.suffix + ".download")
    LOGGER.info("下载受控运行时：%s", url)
    with urllib.request.urlopen(url, timeout=120) as response, temporary.open("wb") as output:
        shutil.copyfileobj(response, output)
    actual = digest(temporary)
    if actual != expected:
        temporary.unlink(missing_ok=True)
        raise RuntimeError(f"下载文件摘要不匹配：{filename}，实际 {actual}")
    temporary.replace(target)
    return target


def safe_extract(archive: Path, destination: Path) -> None:
    destination.mkdir(parents=True, exist_ok=True)
    root = destination.resolve()
    with zipfile.ZipFile(archive) as package:
        for member in package.infolist():
            target = (destination / member.filename).resolve()
            if root != target and root not in target.parents:
                raise RuntimeError(f"压缩包包含越界路径：{member.filename}")
        package.extractall(destination)


def replace_directory(target: Path, source: Path) -> None:
    tools_root = TOOLS.resolve()
    resolved = target.resolve()
    if tools_root != resolved and tools_root not in resolved.parents:
        raise RuntimeError(f"工具目录越界：{resolved}")
    if target.exists():
        shutil.rmtree(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.move(str(source), str(target))


def prepare_tools() -> None:
    python_archive = download(PYTHON_URL, PYTHON_SHA256, "python-3.12.10-embed-amd64.zip")
    rg_archive = download(RG_URL, RG_SHA256, "ripgrep-14.1.1-x86_64-pc-windows-msvc.zip")
    ffmpeg_archive = download(
        FFMPEG_URL, FFMPEG_SHA256,
        "ffmpeg-n8.1.2-44-g7c533d0f86-win64-lgpl-shared-8.1.zip",
    )
    staging = ROOT / ".runtime" / "portable-tools-staging"
    if staging.exists():
        shutil.rmtree(staging)
    python_stage = staging / "python"
    rg_unpack = staging / "rg-unpacked"
    rg_stage = staging / "rg"
    ffmpeg_unpack = staging / "ffmpeg-unpacked"
    ffmpeg_stage = staging / "ffmpeg"
    safe_extract(python_archive, python_stage)
    safe_extract(rg_archive, rg_unpack)
    safe_extract(ffmpeg_archive, ffmpeg_unpack)
    rg_executable = next(rg_unpack.rglob("rg.exe"), None)
    if rg_executable is None:
        raise RuntimeError("ripgrep 压缩包中没有 rg.exe")
    rg_stage.mkdir(parents=True)
    shutil.copy2(rg_executable, rg_stage / "rg.exe")
    for license_file in rg_unpack.rglob("LICENSE*"):
        if license_file.is_file():
            shutil.copy2(license_file, rg_stage / license_file.name)
    replace_directory(TOOLS / "python", python_stage)
    replace_directory(TOOLS / "rg", rg_stage)
    ffmpeg_executable = next(ffmpeg_unpack.rglob("ffmpeg.exe"), None)
    ffprobe_executable = next(ffmpeg_unpack.rglob("ffprobe.exe"), None)
    if ffmpeg_executable is None or ffprobe_executable is None:
        raise RuntimeError("FFmpeg 压缩包缺少 ffmpeg.exe 或 ffprobe.exe")
    ffmpeg_stage.mkdir(parents=True)
    shutil.copytree(
        ffmpeg_executable.parent, ffmpeg_stage / "bin",
        ignore=shutil.ignore_patterns("ffplay.exe"),
    )
    ffmpeg_license = next(ffmpeg_unpack.rglob("LICENSE.txt"), None)
    if ffmpeg_license is None:
        raise RuntimeError("FFmpeg 压缩包缺少许可证文件")
    shutil.copy2(ffmpeg_license, ffmpeg_stage / "LICENSE.txt")
    replace_directory(TOOLS / "ffmpeg", ffmpeg_stage)
    shutil.rmtree(staging, ignore_errors=True)
    prepare_office_packages(TOOLS / "python")
    results = verify_tool_probes(TOOLS)
    LOGGER.info("便携工具探针全部通过：%s", "、".join(result.probe.label for result in results))


def run(command: tuple[str, ...], cwd: Path) -> None:
    executable = shutil.which(command[0])
    if executable is None:
        raise RuntimeError(f"缺少构建命令：{command[0]}")
    resolved_command = (executable, *command[1:])
    LOGGER.info("执行：%s", " ".join(resolved_command))
    process = subprocess.run(resolved_command, cwd=cwd, text=True, stdout=subprocess.PIPE,
                             stderr=subprocess.STDOUT, encoding="utf-8", errors="replace")
    if process.stdout:
        for line in process.stdout.splitlines():
            LOGGER.info("%s", line)
    if process.returncode != 0:
        raise RuntimeError(f"命令失败，退出码 {process.returncode}：{' '.join(resolved_command)}")


def configure_cached_nsis() -> None:
    local_app_data = os.environ.get("LOCALAPPDATA", "").strip()
    if not local_app_data:
        return
    cache = Path(local_app_data) / "electron-builder" / "Cache" / "nsis"
    nsis = cache / "nsis-3.0.4.1"
    resources = cache / "nsis-resources-3.4.1"
    if "ELECTRON_BUILDER_NSIS_DIR" not in os.environ and (nsis / "Bin" / "makensis.exe").is_file():
        os.environ["ELECTRON_BUILDER_NSIS_DIR"] = str(nsis)
        LOGGER.info("复用已安装 NSIS：%s", nsis)
    plugins = resources / "plugins" / "x86-unicode"
    if "ELECTRON_BUILDER_NSIS_RESOURCES_DIR" not in os.environ and plugins.is_dir():
        os.environ["ELECTRON_BUILDER_NSIS_RESOURCES_DIR"] = str(resources)
        LOGGER.info("复用已安装 NSIS 插件：%s", resources)


def verify_portable() -> Path:
    release = CLIENT / "release"
    resources = release / "win-unpacked" / "resources"
    manifest_path = resources / "integrity-manifest.json"
    if not manifest_path.is_file():
        raise RuntimeError(f"缺少完整性清单：{manifest_path}")
    entries = cast(list[IntegrityEntry], json.loads(manifest_path.read_text(encoding="utf-8")))
    if not entries:
        raise RuntimeError("完整性清单为空")
    listed_paths: set[str] = set()
    for entry in entries:
        relative_name = entry["path"]
        target = (resources / relative_name).resolve()
        if resources.resolve() not in target.parents or not target.is_file():
            raise RuntimeError(f"完整性清单路径无效：{relative_name}")
        if digest(target) != entry["sha256"]:
            raise RuntimeError(f"完整性校验失败：{target}")
        listed_paths.add(relative_name.replace("\\", "/"))
    listed_tool_paths = {path for path in listed_paths if path.startswith("tools/")}
    if listed_tool_paths:
        raise RuntimeError("Portable EXE 不应重复内置 U 盘外置工具")
    results = verify_tool_probes(TOOLS)
    LOGGER.info("U 盘外置工具探针全部通过：%s", "、".join(
        result.probe.label for result in results))
    artifacts = sorted(release.glob("dongclaw-*-windows-portable.exe"))
    if not artifacts or artifacts[-1].stat().st_size < 50 * 1024 * 1024:
        raise RuntimeError("Windows Portable EXE 缺失或大小异常")
    LOGGER.info("便携客户端完整性校验通过：%s", artifacts[-1])
    return artifacts[-1]


def package(skip_install: bool = False) -> Path:
    if not skip_install:
        install = ["npm", "install", "--prefer-offline", "--no-audit", "--no-fund"]
        registry = os.environ.get("DONGCLAW_NPM_REGISTRY", "").strip()
        if registry:
            install.append(f"--registry={registry}")
        run(tuple(install), CLIENT)
    run((sys.executable, str(ROOT / "scripts" / "manage.py"), "build", "client"), ROOT)
    configure_cached_nsis()
    run(("npx", "electron-builder", "--win", "portable"), CLIENT)
    artifacts = sorted((CLIENT / "release").glob("dongclaw-*-windows-portable.exe"))
    if not artifacts:
        raise RuntimeError("未找到 Windows Portable EXE 产物")
    LOGGER.info("便携客户端已生成：%s", artifacts[-1])
    return verify_portable()


def main() -> int:
    parser = argparse.ArgumentParser(description="准备内置工具并构建 dongclaw Windows 便携客户端")
    parser.add_argument("--prepare-only", action="store_true", help="只准备并校验 Python、ripgrep 与 FFmpeg")
    parser.add_argument("--package-only", action="store_true", help="跳过工具准备和 npm install，但仍重新构建前端后打包")
    parser.add_argument("--verify-only", action="store_true", help="只校验已生成的 Windows Portable 产物")
    arguments = parser.parse_args()
    try:
        if arguments.verify_only:
            verify_portable()
            return 0
        if not arguments.package_only:
            prepare_tools()
        if not arguments.prepare_only:
            package(skip_install=arguments.package_only)
        return 0
    except Exception as error:
        LOGGER.exception("便携客户端构建失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
