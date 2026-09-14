from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
from pathlib import Path

from manage import LOGGER, ROOT, command_environment

if os.name == "nt":
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")


def import_drafts(username: str) -> int:
    executable = shutil.which("mvn")
    if executable is None:
        LOGGER.error("缺少命令：mvn")
        return 1
    assets = (ROOT / "assets").resolve()
    environment = command_environment()
    environment["DONGCLAW_ADMIN_USERNAME"] = username
    environment["DONGCLAW_OFFICIAL_ASSETS_ROOT"] = str(assets)
    arguments = (
        "--spring.main.web-application-type=none "
        "--dongclaw.command=import-official-assistants"
    )
    log_path = ROOT / "logs" / "official-assistant-import.log"
    LOGGER.info("导入官方 dong虾草稿，日志=%s", log_path)
    with log_path.open("a", encoding="utf-8") as log_stream:
        result = subprocess.run(
            (executable, "spring-boot:run", f"-Dspring-boot.run.arguments={arguments}"),
            cwd=ROOT / "backend",
            env=environment,
            stdout=log_stream,
            stderr=subprocess.STDOUT,
            check=False,
        )
    if result.returncode != 0:
        LOGGER.error("官方 dong虾草稿导入失败，退出码=%s，日志=%s", result.returncode, log_path)
    else:
        LOGGER.info("官方 dong虾草稿导入完成，日志=%s", log_path)
    return result.returncode


def main() -> int:
    parser = argparse.ArgumentParser(description="通过后端本地维护命令导入官方 dong虾草稿")
    parser.add_argument("--administrator", default="admin", help="用于记录审计日志的有效管理员登录名")
    arguments = parser.parse_args()
    return import_drafts(arguments.administrator.strip())


if __name__ == "__main__":
    raise SystemExit(main())
