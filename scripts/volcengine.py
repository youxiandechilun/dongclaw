from __future__ import annotations

import argparse
import base64
import getpass
import json
import logging
import os
import secrets
import shutil
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Final, TypedDict, cast

from manage import ROOT, command_environment

BASE_URL: Final[str] = "https://ark.cn-beijing.volces.com/api/v3"
MASTER_KEY_PATH: Final[Path] = ROOT / ".runtime" / "secrets" / "credential-master.key"
LOG_PATH: Final[Path] = ROOT / "logs" / "configure-volcengine.log"


class ModelItem(TypedDict):
    id: str


class ModelCatalog(TypedDict):
    data: list[ModelItem]


def configure_logging() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("dongclaw.volcengine")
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

if os.name == "nt":
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")


def read_api_key() -> str:
    value = getpass.getpass("火山方舟 API Key（隐藏输入）：").strip()
    if not value:
        raise ValueError("火山方舟 API Key 不能为空")
    return value


def fetch_models(api_key: str, base_url: str) -> tuple[str, ...]:
    request = urllib.request.Request(
        base_url.rstrip("/") + "/models",
        headers={"Accept": "application/json", "Authorization": f"Bearer {api_key}"},
        method="GET",
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            payload = cast(object, json.loads(response.read().decode("utf-8")))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")[:500]
        raise RuntimeError(f"模型目录请求失败：HTTP {error.code} {detail}") from error
    if not isinstance(payload, dict) or not isinstance(payload.get("data"), list):
        raise ValueError("火山方舟模型目录响应格式无效")
    catalog = cast(ModelCatalog, payload)
    result = tuple(
        item["id"] for item in catalog["data"]
        if isinstance(item, dict) and isinstance(item.get("id"), str) and item["id"]
    )
    if not result:
        raise ValueError("火山方舟模型目录没有返回可用模型")
    return result


def ensure_master_key() -> str:
    if MASTER_KEY_PATH.is_file():
        value = MASTER_KEY_PATH.read_text(encoding="ascii").strip()
        if len(base64.b64decode(value, validate=True)) != 32:
            raise ValueError("现有安全凭据主密钥格式无效")
        return value
    MASTER_KEY_PATH.parent.mkdir(parents=True, exist_ok=True)
    value = base64.b64encode(secrets.token_bytes(32)).decode("ascii")
    MASTER_KEY_PATH.write_text(value + "\n", encoding="ascii")
    os.chmod(MASTER_KEY_PATH, 0o600)
    LOGGER.info("已生成本地安全凭据主密钥文件：%s", MASTER_KEY_PATH)
    return value


def probe(base_url: str) -> int:
    api_key = read_api_key()
    try:
        models = fetch_models(api_key, base_url)
    finally:
        api_key = ""
    LOGGER.info("火山方舟模型目录校验通过，共 %s 个模型", len(models))
    for model in models:
        print(model)
    return 0


def configure(
    base_url: str,
    primary_model_id: str,
    fallback_model_id: str,
    admin_username: str,
) -> int:
    api_key = read_api_key()
    master_key = ensure_master_key()
    executable = shutil.which("mvn")
    if executable is None:
        raise RuntimeError("缺少 Maven 命令：mvn")
    environment = command_environment("backend")
    environment["DONGCLAW_CREDENTIAL_MASTER_KEY"] = master_key
    environment["DONGCLAW_VOLCENGINE_API_KEY"] = api_key
    environment["DONGCLAW_VOLCENGINE_BASE_URL"] = base_url.rstrip("/")
    environment["DONGCLAW_VOLCENGINE_PRIMARY_MODEL"] = primary_model_id.strip()
    environment["DONGCLAW_VOLCENGINE_FALLBACK_MODEL"] = fallback_model_id.strip()
    environment["DONGCLAW_ADMIN_USERNAME"] = admin_username.strip()
    arguments = "--spring.main.web-application-type=none --dongclaw.command=configure-volcengine-ai"
    LOGGER.info(
        "开始配置火山方舟 AI 服务，主模型=%s，备用模型=%s",
        primary_model_id,
        fallback_model_id,
    )
    try:
        result = subprocess.run(
            (executable, "spring-boot:run", f"-Dspring-boot.run.arguments={arguments}"),
            cwd=ROOT / "backend",
            env=environment,
            check=False,
        )
    finally:
        api_key = ""
        environment.pop("DONGCLAW_VOLCENGINE_API_KEY", None)
    if result.returncode != 0:
        LOGGER.error("火山方舟配置失败，退出码=%s", result.returncode)
        return result.returncode
    LOGGER.info("火山方舟配置完成")
    return 0


def reconfigure(
    base_url: str,
    primary_model_id: str,
    fallback_model_id: str,
    admin_username: str,
) -> int:
    """复用安全凭据库中的现有 API Key，补充模型与路由，不读取明文。"""
    executable = shutil.which("mvn")
    if executable is None:
        raise RuntimeError("缺少 Maven 命令：mvn")
    environment = command_environment("backend")
    environment["DONGCLAW_VOLCENGINE_BASE_URL"] = base_url.rstrip("/")
    environment["DONGCLAW_VOLCENGINE_PRIMARY_MODEL"] = primary_model_id.strip()
    environment["DONGCLAW_VOLCENGINE_FALLBACK_MODEL"] = fallback_model_id.strip()
    environment["DONGCLAW_ADMIN_USERNAME"] = admin_username.strip()
    arguments = "--spring.main.web-application-type=none --dongclaw.command=configure-volcengine-ai"
    LOGGER.info("复用安全凭据补充火山方舟多模态模型与路由")
    result = subprocess.run(
        (executable, "spring-boot:run", f"-Dspring-boot.run.arguments={arguments}"),
        cwd=ROOT / "backend", env=environment, check=False,
    )
    if result.returncode != 0:
        LOGGER.error("火山方舟补充配置失败，退出码=%s", result.returncode)
        return result.returncode
    LOGGER.info("火山方舟多模态模型与路由补充完成")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="探测并配置火山方舟 AI 服务")
    subparsers = parser.add_subparsers(dest="command", required=True)
    probe_parser = subparsers.add_parser("probe", help="读取当前 API Key 可见的模型目录")
    probe_parser.add_argument("--base-url", default=BASE_URL)
    configure_parser = subparsers.add_parser("configure", help="配置并发布 AI 服务链")
    configure_parser.add_argument("--base-url", default=BASE_URL)
    configure_parser.add_argument("--primary-model-id", required=True)
    configure_parser.add_argument("--fallback-model-id", required=True)
    configure_parser.add_argument("--admin-username", required=True)
    reconfigure_parser = subparsers.add_parser(
        "reconfigure", help="复用安全凭据中已有的 API Key 补充模型和路由")
    reconfigure_parser.add_argument("--base-url", default=BASE_URL)
    reconfigure_parser.add_argument("--primary-model-id", required=True)
    reconfigure_parser.add_argument("--fallback-model-id", required=True)
    reconfigure_parser.add_argument("--admin-username", required=True)
    return parser


def main() -> int:
    arguments = build_parser().parse_args()
    try:
        if arguments.command == "probe":
            return probe(arguments.base_url)
        if arguments.command == "reconfigure":
            return reconfigure(
                arguments.base_url,
                arguments.primary_model_id,
                arguments.fallback_model_id,
                arguments.admin_username,
            )
        return configure(
            arguments.base_url,
            arguments.primary_model_id,
            arguments.fallback_model_id,
            arguments.admin_username,
        )
    except (OSError, ValueError, RuntimeError) as error:
        LOGGER.error("火山方舟维护操作失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
