from __future__ import annotations

import argparse
import base64
import getpass
import logging
import os
import shlex
import shutil
import subprocess
import sys
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path, PurePosixPath
from typing import Final

from manage import ROOT
from server.ssh_transfer import DeploymentTarget, connect, execute, upload_resumable

BACKUP_DIR: Final[Path] = ROOT / ".runtime" / "database-backups"
LOG_PATH: Final[Path] = ROOT / "logs" / "database-transfer.log"
MASTER_KEY_PATH: Final[Path] = ROOT / ".runtime" / "secrets" / "credential-master.key"
WINDOWS_MYSQL_DIR: Final[Path] = Path(r"C:\Program Files\MySQL\MySQL Server 8.0\bin")


@dataclass(frozen=True)
class TransferInputs:
    target: DeploymentTarget
    ssh_password: str
    local_database_password: str
    admin_password: str


def configure_logging() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.database-transfer")
    result.setLevel(logging.INFO)
    if result.handlers:
        return result
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = configure_logging()


def executable(name: str) -> str:
    located = shutil.which(name)
    if located:
        return located
    windows_candidate = WINDOWS_MYSQL_DIR / f"{name}.exe"
    if windows_candidate.is_file():
        return str(windows_candidate)
    raise RuntimeError(f"缺少数据库客户端命令：{name}")


def local_environment(password: str) -> os._Environ[str]:
    environment = os.environ.copy()
    environment["MYSQL_PWD"] = password
    return environment


def local_backup(password: str, stamp: str) -> Path:
    BACKUP_DIR.mkdir(parents=True, exist_ok=True)
    target = BACKUP_DIR / f"local-dongclaw-{stamp}.sql"
    command = (
        executable("mysqldump"), "--host=127.0.0.1", "--port=3306", "--user=root",
        "--single-transaction", "--routines", "--events", "--triggers", "--hex-blob",
        "--set-gtid-purged=OFF", "--add-drop-database", "--databases", "dongclaw",
    )
    LOGGER.info("开始备份本机开发数据库")
    with target.open("wb") as output:
        result = subprocess.run(
            command, stdout=output, stderr=subprocess.PIPE,
            env=local_environment(password), check=False,
        )
    if result.returncode != 0:
        target.unlink(missing_ok=True)
        detail = result.stderr.decode("utf-8", errors="replace").strip()
        raise RuntimeError(f"本机数据库备份失败：{detail}")
    LOGGER.info("本机数据库备份完成：%s，大小=%s", target, target.stat().st_size)
    return target


def remote_backup(inputs: TransferInputs, stamp: str) -> tuple[PurePosixPath, Path]:
    remote_directory = PurePosixPath("/opt/dongclaw/backups")
    remote_path = remote_directory / f"dongclaw-before-migration-{stamp}.sql"
    local_path = BACKUP_DIR / f"server-dongclaw-before-migration-{stamp}.sql"
    with connect(inputs.target, inputs.ssh_password, LOGGER) as client:
        execute(client, "install -d -m 0700 /opt/dongclaw/backups", LOGGER)
        execute(
            client,
            "mysqldump --protocol=socket --single-transaction --routines --events "
            "--triggers --hex-blob --set-gtid-purged=OFF --add-drop-database "
            f"--databases dongclaw > {shlex.quote(str(remote_path))}",
            LOGGER,
        )
        sftp = client.open_sftp()
        try:
            sftp.get(str(remote_path), str(local_path))
        finally:
            sftp.close()
    LOGGER.info("云端迁移前备份完成：%s", remote_path)
    LOGGER.info("云端备份本机副本：%s，大小=%s", local_path, local_path.stat().st_size)
    return remote_path, local_path


def validated_master_key() -> str:
    if not MASTER_KEY_PATH.is_file():
        raise RuntimeError(f"本机安全凭据主密钥不存在：{MASTER_KEY_PATH}")
    value = MASTER_KEY_PATH.read_text(encoding="ascii").strip()
    try:
        decoded = base64.b64decode(value, validate=True)
    except ValueError as error:
        raise RuntimeError("本机安全凭据主密钥不是有效 Base64") from error
    if len(decoded) != 32:
        raise RuntimeError("本机安全凭据主密钥必须是 32 字节")
    return value


def replace_environment_value(content: str, name: str, value: str) -> str:
    prefix = f"{name}="
    lines = content.splitlines()
    replaced = False
    result: list[str] = []
    for line in lines:
        if line.startswith(prefix):
            result.append(prefix + value)
            replaced = True
        else:
            result.append(line)
    if not replaced:
        result.append(prefix + value)
    return "\n".join(result) + "\n"


def write_remote_text(client, path: PurePosixPath, content: str, mode: int = 0o600) -> None:
    sftp = client.open_sftp()
    try:
        with sftp.file(str(path), "w") as stream:
            stream.write(content)
        sftp.chmod(str(path), mode)
    finally:
        sftp.close()


def migrate(inputs: TransferInputs) -> None:
    stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
    local_dump = local_backup(inputs.local_database_password, stamp)
    remote_dump, _ = remote_backup(inputs, stamp)
    master_key = validated_master_key()
    remote_upload = PurePosixPath(f"/tmp/dongclaw-local-{stamp}.sql.upload")
    upload_resumable(inputs.target, inputs.ssh_password, local_dump, remote_upload, LOGGER)
    environment_backup = PurePosixPath(
        f"/opt/dongclaw/backups/dongclaw.env-before-migration-{stamp}")
    with connect(inputs.target, inputs.ssh_password, LOGGER) as client:
        sftp = client.open_sftp()
        try:
            with sftp.file("/etc/dongclaw/dongclaw.env", "r") as stream:
                original_environment = stream.read().decode("utf-8")
        finally:
            sftp.close()
        updated_environment = replace_environment_value(
            original_environment, "DONGCLAW_CREDENTIAL_MASTER_KEY", master_key)
        environment_upload = PurePosixPath("/tmp/dongclaw.env.database-migration.upload")
        admin_upload = PurePosixPath("/tmp/dongclaw-admin-reset.env")
        write_remote_text(client, environment_upload, updated_environment)
        write_remote_text(
            client,
            admin_upload,
            "DONGCLAW_ADMIN_USERNAME=admin\n"
            f"DONGCLAW_ADMIN_PASSWORD={inputs.admin_password}\n"
            "DONGCLAW_ADMIN_DISPLAY_NAME=系统管理员\n",
        )
        execute(
            client,
            "set -eu; systemctl stop dongclaw; "
            f"cp -p /etc/dongclaw/dongclaw.env {shlex.quote(str(environment_backup))}; "
            "install -o root -g root -m 0600 /tmp/dongclaw.env.database-migration.upload "
            "/etc/dongclaw/dongclaw.env; "
            f"mysql --protocol=socket < {shlex.quote(str(remote_upload))}; "
            "set -a; source /etc/dongclaw/dongclaw.env; "
            "source /tmp/dongclaw-admin-reset.env; set +a; "
            "runuser -u dongclaw -p -- /usr/lib/jvm/jre-21-openjdk/bin/java "
            "-jar /opt/dongclaw/current/backend.jar --spring.main.web-application-type=none "
            "--dongclaw.command=reset-admin-password; "
            "rm -f /tmp/dongclaw.env.database-migration.upload "
            "/tmp/dongclaw-admin-reset.env "
            f"{shlex.quote(str(remote_upload))}; "
            "systemctl start dongclaw; "
            "for i in $(seq 1 45); do curl -fsS http://127.0.0.1:18081/actuator/health "
            "&& exit 0; sleep 2; done; exit 1",
            LOGGER,
        )
        execute(
            client,
            "mysqlshow --protocol=socket --count dongclaw | "
            "grep -E 'official_assistants|official_assistant_manifests|skills[[:space:]]|"
            "skill_categories|ai_models|ai_scene_routes|point_accounts|point_transactions|users[[:space:]]'",
            LOGGER,
        )
    LOGGER.info("云端数据库迁移完成；可恢复备份：%s", remote_dump)


def read_inputs(arguments: argparse.Namespace) -> TransferInputs:
    target = DeploymentTarget(
        arguments.host, arguments.port, arguments.username, arguments.domain)
    ssh_password = os.environ.get("DONGCLAW_SSH_PASSWORD") or getpass.getpass(
        f"{target.username}@{target.host} SSH 密码：")
    local_password = os.environ.get("DONGCLAW_LOCAL_DB_PASSWORD") or getpass.getpass(
        "本机 dongclaw 数据库 root 密码：")
    admin_password = os.environ.get("DONGCLAW_ADMIN_PASSWORD") or getpass.getpass(
        "迁移后云端 admin 密码：")
    if not ssh_password or not local_password or not admin_password:
        raise RuntimeError("SSH、本机数据库和管理员密码都不能为空")
    return TransferInputs(target, ssh_password, local_password, admin_password)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="备份并迁移 dongclaw 开发数据库到云服务器")
    parser.add_argument("command", choices=("backup", "migrate"))
    parser.add_argument("--host", required=True)
    parser.add_argument("--port", type=int, default=22)
    parser.add_argument("--username", default="root")
    parser.add_argument("--domain", required=True)
    return parser


def main() -> int:
    try:
        arguments = build_parser().parse_args()
        inputs = read_inputs(arguments)
        stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
        if arguments.command == "backup":
            local_backup(inputs.local_database_password, stamp)
            remote_backup(inputs, stamp)
        else:
            migrate(inputs)
        return 0
    except (OSError, RuntimeError, ValueError) as error:
        LOGGER.exception("数据库传输失败：%s", error)
        return 1


if __name__ == "__main__":
    if sys.platform == "win32":
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    raise SystemExit(main())
