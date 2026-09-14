from __future__ import annotations

import logging
import shlex
import time
from dataclasses import dataclass
from pathlib import Path, PurePosixPath
from typing import Final

import paramiko

CONNECT_ATTEMPTS: Final[int] = 6
MAX_UPLOAD_RECONNECTS: Final[int] = 8
UPLOAD_BLOCK_SIZE: Final[int] = 256 * 1024
PROGRESS_INTERVAL: Final[int] = 4 * 1024 * 1024


@dataclass(frozen=True)
class DeploymentTarget:
    host: str
    port: int
    username: str
    domain: str


def connect(
    target: DeploymentTarget,
    password: str,
    logger: logging.Logger,
) -> paramiko.SSHClient:
    last_error: Exception | None = None
    for attempt in range(1, CONNECT_ATTEMPTS + 1):
        client = paramiko.SSHClient()
        client.load_system_host_keys()
        client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
        try:
            client.connect(
                hostname=target.host,
                port=target.port,
                username=target.username,
                password=password,
                allow_agent=False,
                look_for_keys=False,
                timeout=20,
                banner_timeout=30,
                auth_timeout=20,
            )
            transport = client.get_transport()
            if transport is None:
                raise paramiko.SSHException("SSH 传输层未建立")
            transport.set_keepalive(10)
            fingerprint = transport.get_remote_server_key().get_fingerprint().hex()
            logger.info(
                "SSH 密码连接已建立：%s@%s:%s，主机指纹=%s",
                target.username,
                target.host,
                target.port,
                fingerprint,
            )
            return client
        except (EOFError, OSError, paramiko.SSHException) as error:
            client.close()
            last_error = error
            logger.warning("SSH 第 %s 次连接失败，准备重试", attempt)
            if attempt < CONNECT_ATTEMPTS:
                time.sleep(min(attempt * 5, 30))
    raise RuntimeError("SSH 连续六次握手失败") from last_error


def execute(
    client: paramiko.SSHClient,
    command: str,
    logger: logging.Logger,
    *,
    check: bool = True,
) -> str:
    logger.info("远程执行：%s", command.split(" ", 1)[0])
    _, stdout, stderr = client.exec_command(command, get_pty=True, timeout=1800)
    output = stdout.read().decode("utf-8", errors="replace")
    error = stderr.read().decode("utf-8", errors="replace")
    code = stdout.channel.recv_exit_status()
    combined = "\n".join(value.strip() for value in (output, error) if value.strip())
    if combined:
        logger.info("%s", combined)
    if check and code != 0:
        raise RuntimeError(f"远程命令失败，退出码={code}")
    return combined


def _remote_size(client: paramiko.SSHClient, remote: str) -> int:
    _, stdout, stderr = client.exec_command(f"stat -c %s {remote}", timeout=30)
    output = stdout.read().decode("ascii", errors="strict").strip()
    error = stderr.read().decode("utf-8", errors="replace").strip()
    code = stdout.channel.recv_exit_status()
    if code != 0:
        raise RuntimeError(f"无法读取服务器临时文件大小：{error}")
    return int(output)


def _stream_remaining(
    client: paramiko.SSHClient,
    source_path: Path,
    remote: str,
    position: int,
    total_size: int,
    logger: logging.Logger,
) -> int:
    transport = client.get_transport()
    if transport is None or not transport.is_active():
        raise paramiko.SSHException("SSH 传输层已断开")
    channel = transport.open_session(timeout=30)
    channel.settimeout(180)
    channel.exec_command(f"cat >> {remote}")
    next_progress = min(position + PROGRESS_INTERVAL, total_size)
    with source_path.open("rb") as source:
        source.seek(position)
        while position < total_size:
            block = source.read(min(UPLOAD_BLOCK_SIZE, total_size - position))
            if not block:
                raise RuntimeError("本地发布归档提前结束")
            channel.sendall(block)
            position += len(block)
            if position >= next_progress or position == total_size:
                logger.info("发布归档持续上传：%s/%s", position, total_size)
                next_progress = min(position + PROGRESS_INTERVAL, total_size)
    channel.shutdown_write()
    code = channel.recv_exit_status()
    error = channel.makefile_stderr("rb").read().decode("utf-8", errors="replace").strip()
    channel.close()
    if code != 0:
        raise RuntimeError(f"远程归档写入失败：{error}")
    return position


def upload_resumable(
    target: DeploymentTarget,
    password: str,
    source_path: Path,
    remote_path: PurePosixPath,
    logger: logging.Logger,
) -> None:
    total_size = source_path.stat().st_size
    remote = shlex.quote(str(remote_path))
    client = connect(target, password, logger)
    execute(client, f": > {remote}", logger)
    failures = 0
    try:
        while True:
            try:
                position = _remote_size(client, remote)
                if position > total_size:
                    raise RuntimeError("服务器端临时归档大于本地归档")
                if position == total_size:
                    break
                _stream_remaining(
                    client, source_path, remote, position, total_size, logger)
            except (EOFError, OSError, paramiko.SSHException):
                failures += 1
                client.close()
                if failures > MAX_UPLOAD_RECONNECTS:
                    raise RuntimeError("上传连接连续中断，已停止自动重连")
                logger.warning(
                    "上传连接真实中断，将按服务器已收字节续传（第 %s 次）", failures)
                time.sleep(min(failures * 5, 30))
                client = connect(target, password, logger)
    finally:
        client.close()
    logger.info("发布归档上传完成：%s", remote_path)
