from __future__ import annotations

import argparse
import logging
import os
import subprocess
import time
from pathlib import Path
from typing import Final


ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_DIR: Final[Path] = ROOT / "logs"
LOG_PATH: Final[Path] = LOG_DIR / "restart-portable.log"
ELECTRON_PROCESS_NAME: Final[str] = "dongclaw.exe"


def configure_logging() -> logging.Logger:
    LOG_DIR.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("dongclaw.restart-portable")
    logger.setLevel(logging.INFO)
    if logger.handlers:
        return logger
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    file_handler = logging.FileHandler(LOG_PATH, encoding="utf-8")
    stream_handler = logging.StreamHandler()
    file_handler.setFormatter(formatter)
    stream_handler.setFormatter(formatter)
    logger.addHandler(file_handler)
    logger.addHandler(stream_handler)
    return logger


LOGGER = configure_logging()


def stop_image(image_name: str) -> None:
    result = subprocess.run(
        ("taskkill", "/IM", image_name, "/T", "/F"),
        check=False,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    if result.returncode == 0:
        LOGGER.info("已停止现有客户端进程：%s", image_name)


def restart(executable: Path, stop_only: bool = False) -> int:
    resolved = executable.resolve(strict=True)
    if resolved.suffix.lower() != ".exe":
        LOGGER.error("客户端路径不是 EXE：%s", resolved)
        return 2
    if os.name != "nt":
        LOGGER.error("Portable 客户端重启脚本仅支持 Windows")
        return 2

    stop_image(resolved.name)
    if resolved.name.lower() != ELECTRON_PROCESS_NAME:
        stop_image(ELECTRON_PROCESS_NAME)
    if stop_only:
        LOGGER.info("Portable 客户端已停止：%s", resolved)
        return 0
    time.sleep(1)

    process = subprocess.Popen(
        (str(resolved),),
        cwd=resolved.parent,
        creationflags=subprocess.DETACHED_PROCESS | subprocess.CREATE_NEW_PROCESS_GROUP,
        close_fds=True,
    )
    LOGGER.info("已启动 Portable 客户端：%s，启动进程 PID=%s", resolved, process.pid)
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="重启 dongclaw Windows Portable 客户端")
    parser.add_argument("--executable", type=Path, required=True, help="Portable EXE 完整路径")
    parser.add_argument("--stop-only", action="store_true", help="只停止客户端，不重新启动")
    args = parser.parse_args()
    return restart(args.executable, args.stop_only)


if __name__ == "__main__":
    raise SystemExit(main())
