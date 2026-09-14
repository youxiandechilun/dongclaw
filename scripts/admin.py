from __future__ import annotations

import argparse
import getpass
import shutil
import subprocess

from manage import LOGGER, ROOT, command_environment


def create_admin() -> int:
    username = input("管理员登录名：").strip()
    display_name = input("管理员显示名称：").strip()
    password = getpass.getpass("初始管理员口令：")
    password_confirmation = getpass.getpass("再次输入初始管理员口令：")
    if password != password_confirmation:
        LOGGER.error("两次输入的管理员口令不一致")
        return 1
    executable = shutil.which("mvn")
    if executable is None:
        LOGGER.error("缺少命令：mvn")
        return 1
    environment = command_environment()
    environment["DONGCLAW_ADMIN_USERNAME"] = username
    environment["DONGCLAW_ADMIN_PASSWORD"] = password
    environment["DONGCLAW_ADMIN_DISPLAY_NAME"] = display_name
    arguments = "--spring.main.web-application-type=none --dongclaw.command=create-admin"
    LOGGER.info("执行初始管理员创建")
    result = subprocess.run(
        (executable, "spring-boot:run", f"-Dspring-boot.run.arguments={arguments}"),
        cwd=ROOT / "backend",
        env=environment,
        check=False,
    )
    if result.returncode != 0:
        LOGGER.error("初始管理员创建失败，退出码=%s", result.returncode)
        return result.returncode
    LOGGER.info("初始管理员创建完成")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="dongclaw 管理员维护入口")
    parser.add_argument("command", choices=("create",))
    return parser


def main() -> int:
    arguments = build_parser().parse_args()
    if arguments.command == "create":
        return create_admin()
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
