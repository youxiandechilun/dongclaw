from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
from pathlib import Path
from typing import Final

from manage import LOGGER, ROOT

MIGRATION_DIR: Final[Path] = ROOT / "database" / "migrations"
APPLICATION_CONFIG: Final[Path] = ROOT / "backend" / "src" / "main" / "resources" / "application.yml"


def migration_path(number: int) -> Path:
    matches = tuple(MIGRATION_DIR.glob(f"{number:03d}_*.sql"))
    if len(matches) != 1:
        raise ValueError(f"迁移编号 {number:03d} 必须唯一，实际找到 {len(matches)} 个文件")
    return matches[0]


def apply_migration(number: int) -> int:
    executable = shutil.which("mysql")
    if executable is None:
        LOGGER.error("缺少 MySQL 8 客户端命令：mysql")
        return 1
    password = database_password()
    if not password:
        LOGGER.error("缺少 DONGCLAW_DB_PASSWORD，迁移未执行")
        return 1
    path = migration_path(number)
    environment = os.environ.copy()
    environment["MYSQL_PWD"] = password
    database_name = os.environ.get("DONGCLAW_DB_NAME", "dongclaw").strip()
    database_user = os.environ.get(
        "DONGCLAW_DB_USER", os.environ.get("SPRING_DATASOURCE_USERNAME", "root")
    ).strip()
    if not database_name:
        LOGGER.error("DONGCLAW_DB_NAME 不能为空，迁移未执行")
        return 1
    command = (
        executable,
        "--host=127.0.0.1",
        "--port=3306",
        f"--user={database_user}",
        f"--database={database_name}",
        "--default-character-set=utf8mb4",
    )
    LOGGER.info("执行数据库迁移：%s", path)
    with path.open("r", encoding="utf-8") as source:
        result = subprocess.run(command, stdin=source, env=environment, check=False)
    if result.returncode != 0:
        LOGGER.error("数据库迁移失败：%s，退出码=%s", path, result.returncode)
        return result.returncode
    LOGGER.info("数据库迁移成功：%s", path)
    return 0


def verify_assistant_routes() -> int:
    executable = shutil.which("mysql")
    password = database_password()
    if executable is None or not password:
        LOGGER.error("缺少 MySQL 8 客户端或数据库密码，无法核验路由")
        return 1
    environment = os.environ.copy()
    environment["MYSQL_PWD"] = password
    database_name = os.environ.get("DONGCLAW_DB_NAME", "dongclaw").strip()
    database_user = os.environ.get(
        "DONGCLAW_DB_USER", os.environ.get("SPRING_DATASOURCE_USERNAME", "root")
    ).strip()
    sql = """
        SELECT base_route.scene_code,
               COUNT(route.id) AS active_route_count,
               GROUP_CONCAT(route.required_capability ORDER BY route.required_capability)
        FROM ai_scene_routes base_route
        LEFT JOIN ai_scene_routes route
          ON route.status = 'ACTIVE'
         AND route.scene_code IN (
             base_route.scene_code,
             CONCAT(base_route.scene_code, '_IMAGE_UNDERSTANDING'),
             CONCAT(base_route.scene_code, '_IMAGE_GENERATION'),
             CONCAT(base_route.scene_code, '_VIDEO_GENERATION')
         )
        WHERE base_route.status = 'ACTIVE'
          AND base_route.required_capability = 'TEXT_GENERATION'
          AND CHAR_LENGTH(base_route.scene_code) <= 43
        GROUP BY base_route.scene_code
        ORDER BY base_route.scene_code
    """
    result = subprocess.run(
        (executable, "--host=127.0.0.1", "--port=3306", f"--user={database_user}",
         f"--database={database_name}", "--default-character-set=utf8mb4",
         "--batch", "--skip-column-names", f"--execute={sql}"),
        env=environment, check=False, capture_output=True, text=True,
    )
    if result.returncode != 0:
        LOGGER.error("dong虾场景路由核验失败：%s", result.stderr.strip())
        return result.returncode
    incomplete = []
    for line in result.stdout.splitlines():
        scene_code, count, capabilities = line.split("\t", 2)
        LOGGER.info("场景=%s，活动路由=%s，能力=%s", scene_code, count, capabilities)
        if count != "4":
            incomplete.append(scene_code)
    if incomplete:
        LOGGER.error("以下场景未配置完整四能力路由：%s", ", ".join(incomplete))
        return 1
    LOGGER.info("全部活动 dong虾文本场景均已配置文本、图片理解、图片生成和视频生成路由")
    return 0


def database_password() -> str | None:
    configured = os.environ.get("DONGCLAW_DB_PASSWORD") or os.environ.get(
        "SPRING_DATASOURCE_PASSWORD"
    )
    if configured:
        return configured
    if not APPLICATION_CONFIG.is_file():
        return None
    for line in APPLICATION_CONFIG.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if not stripped.startswith("password:"):
            continue
        value = stripped.partition(":")[2].strip().strip("\"'")
        placeholder = re.fullmatch(r"\$\{[A-Z0-9_]+:(.*)}", value)
        if placeholder:
            return placeholder.group(1)
        return value or None
    return None


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="dongclaw 数据库迁移入口")
    parser.add_argument("command", choices=("apply", "verify-assistant-routes"))
    parser.add_argument("number", type=int, nargs="?")
    return parser


def main() -> int:
    arguments = build_parser().parse_args()
    if arguments.command == "apply":
        if arguments.number is None:
            raise SystemExit("apply 命令必须指定迁移编号")
        return apply_migration(arguments.number)
    if arguments.command == "verify-assistant-routes":
        return verify_assistant_routes()
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
