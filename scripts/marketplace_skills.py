from __future__ import annotations

import argparse
import logging
import shutil
import subprocess
import sys
from pathlib import Path
from typing import Final

from manage import ROOT, command_environment

LOG_PATH: Final[Path] = ROOT / "logs" / "configure-marketplace-skills.log"


def logger() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.marketplace-skills")
    result.setLevel(logging.INFO)
    if result.handlers:
        return result
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = logger()


def configure(administrator: str) -> int:
    executable = shutil.which("mvn")
    if executable is None:
        raise RuntimeError("缺少 Maven 命令：mvn")
    environment = command_environment("backend")
    environment["DONGCLAW_ASSETS_ROOT"] = str(ROOT / "assets")
    environment["DONGCLAW_ADMIN_USERNAME"] = administrator.strip()
    arguments = "--spring.main.web-application-type=none --dongclaw.command=configure-marketplace-skills"
    LOGGER.info("开始把 assets 中的官方 Skill 发布到 Skill 大厅")
    result = subprocess.run(
        (executable, "spring-boot:run", f"-Dspring-boot.run.arguments={arguments}"),
        cwd=ROOT / "backend", env=environment, check=False,
    )
    if result.returncode == 0:
        LOGGER.info("Skill 大厅配置完成")
    else:
        LOGGER.error("Skill 大厅配置失败，退出码=%s", result.returncode)
    return result.returncode


def main() -> int:
    parser = argparse.ArgumentParser(description="发布 dongclaw 官方 Skill 到 Skill 大厅")
    parser.add_argument("--administrator", default="admin")
    arguments = parser.parse_args()
    try:
        return configure(arguments.administrator)
    except (OSError, RuntimeError, ValueError) as error:
        LOGGER.error("Skill 大厅维护操作失败：%s", error)
        return 1


if __name__ == "__main__":
    if sys.platform == "win32":
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    raise SystemExit(main())
