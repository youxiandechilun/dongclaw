from __future__ import annotations

import argparse
import getpass
import logging
import secrets
import shlex
import shutil
import subprocess
import sys
import tarfile
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path, PurePosixPath
from typing import Final

import paramiko

from server.ssh_transfer import DeploymentTarget, connect, execute, upload_resumable

ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_FILE: Final[Path] = ROOT / "logs" / "deploy-server.log"
SERVER_ASSETS: Final[Path] = ROOT / "scripts" / "server"
CLIENT_APPLICATION_ORIGIN: Final[str] = "dongclaw-app://app"


@dataclass(frozen=True)
class ReleaseAssets:
    release_id: str
    jar: Path
    admin_dist: Path


def configure_logging() -> logging.Logger:
    LOG_FILE.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.deploy-server")
    result.setLevel(logging.INFO)
    if result.handlers:
        return result
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_FILE, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = configure_logging()


def audit(client: paramiko.SSHClient) -> None:
    command = (
        "set -eu; uname -a; cat /etc/os-release; "
        "printf 'CPU='; nproc; free -h; df -h /; "
        "for c in nginx mysql java certbot; do command -v $c || true; done; "
        "ss -lntp || true; "
        "printf '\\n=== 18080 PROCESS ===\\n'; "
        "pid=$(ss -lntp 2>/dev/null | sed -n 's/.*:18080 .*pid=\\([0-9]*\\).*/\\1/p' | head -1); "
        "if [ -n \"$pid\" ]; then ps -p \"$pid\" -o pid,user,lstart,args --no-headers; fi; "
        "printf '\\n=== DONGCLAW SERVICE ===\\n'; systemctl cat dongclaw 2>/dev/null || true; "
        "printf '\\n=== APP DIRECTORIES ===\\n'; ls -la /opt /opt/dongclaw 2>/dev/null || true; "
        "printf '\\n=== NGINX DOMAINS ===\\n'; nginx -T 2>/dev/null | grep -nE 'server_name|include.*/(conf.d|sites-enabled)' || true; "
        "printf '\\n=== CERTIFICATES ===\\n'; certbot certificates 2>/dev/null || true; "
        "printf '\\n=== MYSQL DATABASES ===\\n'; mysql --protocol=socket --batch --skip-column-names --execute='SHOW DATABASES' 2>/dev/null || true"
    )
    execute(client, command, LOGGER)


def run_local(command: tuple[str, ...]) -> None:
    executable = shutil.which(command[0])
    if executable is None:
        raise RuntimeError(f"缺少本地命令：{command[0]}")
    LOGGER.info("本地执行：%s", " ".join(command))
    result = subprocess.run((executable, *command[1:]), cwd=ROOT, check=False)
    if result.returncode != 0:
        raise RuntimeError(f"本地命令失败，退出码={result.returncode}")


def build_release(skip_build: bool = False) -> ReleaseAssets:
    if not skip_build:
        run_local((sys.executable, str(ROOT / "scripts" / "manage.py"), "build", "backend"))
        run_local((sys.executable, str(ROOT / "scripts" / "manage.py"), "build", "admin"))
    jars = sorted((ROOT / "backend" / "target").glob("dongclaw-backend-*.jar"))
    jars = [path for path in jars if not path.name.endswith(".jar.original")]
    admin_dist = ROOT / "admin" / "dist"
    if not jars or not (admin_dist / "index.html").is_file():
        raise RuntimeError("后端 JAR 或管理员前端构建产物缺失")
    return ReleaseAssets(datetime.now().strftime("%Y%m%d-%H%M%S"), jars[-1], admin_dist)


def ensure_remote_directory(sftp: paramiko.SFTPClient, path: PurePosixPath) -> None:
    current = PurePosixPath("/")
    for part in path.parts[1:]:
        current /= part
        try:
            sftp.stat(str(current))
        except FileNotFoundError:
            sftp.mkdir(str(current))


def write_remote(sftp: paramiko.SFTPClient, target: PurePosixPath, content: str, mode: int) -> None:
    with sftp.file(str(target), "w") as stream:
        stream.write(content)
    sftp.chmod(str(target), mode)


def configure_client_origin(client: paramiko.SSHClient) -> None:
    environment_path = PurePosixPath("/etc/dongclaw/dongclaw.env")
    temporary_path = PurePosixPath("/tmp/dongclaw.env.client-origin.upload")
    sftp = client.open_sftp()
    try:
        with sftp.file(str(environment_path), "r") as stream:
            content = stream.read().decode("utf-8")
        prefix = "DONGCLAW_ALLOWED_ORIGINS="
        updated_lines: list[str] = []
        found = False
        for line in content.splitlines():
            if not line.startswith(prefix):
                updated_lines.append(line)
                continue
            origins = [value.strip() for value in line[len(prefix):].strip("'\"").split(",") if value.strip()]
            if CLIENT_APPLICATION_ORIGIN not in origins:
                origins.append(CLIENT_APPLICATION_ORIGIN)
            updated_lines.append(f"{prefix}{','.join(origins)}")
            found = True
        if not found:
            updated_lines.append(f"{prefix}{CLIENT_APPLICATION_ORIGIN}")
        write_remote(sftp, temporary_path, "\n".join(updated_lines) + "\n", 0o600)
    finally:
        sftp.close()
    execute(
        client,
        "install -o root -g root -m 0600 "
        f"{shlex.quote(str(temporary_path))} {shlex.quote(str(environment_path))} && "
        f"rm -f {shlex.quote(str(temporary_path))} && "
        "systemctl restart dongclaw && "
        "for i in $(seq 1 30); do curl -fsS http://127.0.0.1:18081/actuator/health && exit 0; sleep 2; done; exit 1",
        LOGGER,
    )


def environment_content(target: DeploymentTarget) -> str:
    database_password = secrets.token_urlsafe(32)
    credential_key = secrets.token_urlsafe(48)
    origins = f"https://{target.domain},{CLIENT_APPLICATION_ORIGIN}"
    return "\n".join((
        "SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:3306/dongclaw?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'",
        "SPRING_DATASOURCE_USERNAME=dongclaw",
        f"SPRING_DATASOURCE_PASSWORD={database_password}",
        f"DONGCLAW_CREDENTIAL_MASTER_KEY={credential_key}",
        "DONGCLAW_DEVELOPMENT_LOGIN_ENABLED=true",
        f"DONGCLAW_ALLOWED_ORIGINS={origins}",
        "DONGCLAW_LOG_DIR=/var/log/dongclaw",
        "SERVER_ADDRESS=127.0.0.1",
        "SERVER_PORT=18081",
        "",
    ))


def create_release_archive(assets: ReleaseAssets) -> Path:
    archive_directory = ROOT / ".runtime" / "server-deploy"
    archive_directory.mkdir(parents=True, exist_ok=True)
    archive = archive_directory / f"dongclaw-{assets.release_id}.tar.gz"
    with tarfile.open(archive, "w:gz") as package:
        package.add(assets.jar, arcname="backend.jar")
        package.add(assets.admin_dist, arcname="admin")
        package.add(ROOT / "database" / "migrations", arcname="migrations")
        package.add(SERVER_ASSETS / "provision.sh", arcname="provision.sh")
        package.add(SERVER_ASSETS / "dongclaw.service", arcname="dongclaw.service")
        package.add(SERVER_ASSETS / "nginx.conf", arcname="nginx.conf")
    LOGGER.info("服务器发布归档已生成：%s，大小=%s", archive, archive.stat().st_size)
    return archive


def deploy(
    target: DeploymentTarget,
    password: str,
    assets: ReleaseAssets,
    reset_admin_password: bool,
) -> tuple[str, str]:
    admin_password = secrets.token_urlsafe(18)
    staging = PurePosixPath(f"/tmp/dongclaw-{assets.release_id}")
    remote_archive = PurePosixPath(f"/tmp/dongclaw-{assets.release_id}.tar.gz.upload")
    archive = create_release_archive(assets)
    try:
        upload_resumable(target, password, archive, remote_archive, LOGGER)
        with connect(target, password, LOGGER) as client:
            unpack = " ".join((
                "install -d -m 0700", shlex.quote(str(staging)), "&&",
                "tar -xzf", shlex.quote(str(remote_archive)), "-C", shlex.quote(str(staging)), "&&",
                "rm -f", shlex.quote(str(remote_archive)),
            ))
            execute(client, unpack, LOGGER)
            sftp = client.open_sftp()
            write_remote(sftp, PurePosixPath("/tmp/dongclaw.env.upload"), environment_content(target), 0o600)
            admin_environment = (
                "DONGCLAW_ADMIN_USERNAME=admin\n"
                f"DONGCLAW_ADMIN_PASSWORD={admin_password}\n"
                "DONGCLAW_ADMIN_DISPLAY_NAME=系统管理员\n"
                f"DONGCLAW_ADMIN_RESET={'true' if reset_admin_password else 'false'}\n"
            )
            write_remote(sftp, PurePosixPath("/tmp/dongclaw-admin.env.upload"), admin_environment, 0o600)
            sftp.close()
            command = " ".join((
                "bash", shlex.quote(str(staging / "provision.sh")),
                shlex.quote(str(staging)), shlex.quote(assets.release_id), shlex.quote(target.domain),
            ))
            print(f"ADMIN_PASSWORD_CANDIDATE={admin_password}", flush=True)
            execute(client, command, LOGGER)
    finally:
        archive.unlink(missing_ok=True)
    return "admin", admin_password


def parse_arguments() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="审计并部署 dongclaw 云服务器")
    parser.add_argument(
        "command",
        choices=("audit", "deploy", "configure-client-origin", "verify"),
    )
    parser.add_argument("--host", required=True)
    parser.add_argument("--port", type=int, default=22)
    parser.add_argument("--username", default="root")
    parser.add_argument("--domain", required=True)
    parser.add_argument("--skip-build", action="store_true", help="复用已通过校验的本地构建产物")
    parser.add_argument("--reset-admin-password", action="store_true", help="部署时重置 admin 管理员口令")
    return parser.parse_args()


def main() -> int:
    arguments = parse_arguments()
    target = DeploymentTarget(arguments.host, arguments.port, arguments.username, arguments.domain)
    try:
        assets = build_release(arguments.skip_build) if arguments.command == "deploy" else None
        password = getpass.getpass(f"{target.username}@{target.host} SSH 密码：")
        if arguments.command == "deploy":
            if assets is None:
                raise RuntimeError("部署构建产物缺失")
            username, admin_password = deploy(
                target, password, assets, arguments.reset_admin_password)
            print(f"INITIAL_ADMIN_USERNAME={username}")
            print(f"INITIAL_ADMIN_PASSWORD={admin_password}")
            return 0
        with connect(target, password, LOGGER) as client:
            if arguments.command == "audit":
                audit(client)
            elif arguments.command == "configure-client-origin":
                configure_client_origin(client)
            else:
                execute(
                    client,
                    "set -eu; "
                    "systemctl is-active dongclaw nginx mysqld; "
                    "curl -fsS http://127.0.0.1:18081/actuator/health; "
                    "test \"$(mysql --protocol=socket --batch --skip-column-names "
                    "--execute=\"SELECT COUNT(*) FROM information_schema.statistics "
                    "WHERE table_schema='dongclaw' AND table_name='ai_local_action_batches' "
                    "AND index_name='uk_ai_local_action_batches_task'\")\" = 0; "
                    "printf '\\nDB_MIGRATION_055=APPLIED\\n'; "
                    "printf 'PUBLIC_SITE_HTTP='; "
                    "curl -A 'dongclaw-server-verifier/0.1' -L -sS -o /dev/null "
                    "--connect-timeout 3 --max-time 10 -w '%{http_code}\\n' "
                    f"https://{target.domain}/; "
                    "printf 'BING_HTTP='; "
                    "curl -A 'Mozilla/5.0 dongclaw/0.1' -L -sS -o /dev/null "
                    "--connect-timeout 3 --max-time 10 -w '%{http_code}\\n' "
                    "'https://www.bing.com/search?q=dongclaw&count=6'; "
                    "printf 'DUCKDUCKGO_HTTP='; "
                    "curl -A 'Mozilla/5.0 dongclaw/0.1' -L -sS -o /dev/null "
                    "--connect-timeout 3 --max-time 10 -w '%{http_code}\\n' "
                    "'https://html.duckduckgo.com/html/?q=dongclaw'",
                    LOGGER,
                )
        return 0
    except Exception as error:
        LOGGER.exception("服务器操作失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
