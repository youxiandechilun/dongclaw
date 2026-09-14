from __future__ import annotations

import argparse
import json
import logging
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Final


ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_PATH: Final[Path] = ROOT / "logs" / "probe-model-endpoints.log"
REPORT_PATH: Final[Path] = ROOT / "discuss" / "国产多模态模型端点探测.json"


@dataclass(frozen=True)
class EndpointProbe:
    provider: str
    capability: str
    method: str
    url: str


@dataclass(frozen=True)
class ProbeResult:
    provider: str
    capability: str
    method: str
    url: str
    reachable: bool
    status: int | None
    content_type: str | None
    response_excerpt: str


PROBES: Final[tuple[EndpointProbe, ...]] = (
    EndpointProbe("火山方舟", "模型目录", "GET", "https://ark.cn-beijing.volces.com/api/v3/models"),
    EndpointProbe("火山方舟", "文本/视觉对话", "POST", "https://ark.cn-beijing.volces.com/api/v3/chat/completions"),
    EndpointProbe("火山方舟", "图片生成", "POST", "https://ark.cn-beijing.volces.com/api/v3/images/generations"),
    EndpointProbe("火山方舟", "视频生成任务", "POST", "https://ark.cn-beijing.volces.com/api/v3/contents/generations/tasks"),
    EndpointProbe("智谱开放平台", "文本/视觉对话", "POST", "https://open.bigmodel.cn/api/paas/v4/chat/completions"),
    EndpointProbe("智谱开放平台", "图片生成", "POST", "https://open.bigmodel.cn/api/paas/v4/images/generations"),
    EndpointProbe("智谱开放平台", "视频生成任务", "POST", "https://open.bigmodel.cn/api/paas/v4/videos/generations"),
    EndpointProbe("DeepSeek", "模型目录", "GET", "https://api.deepseek.com/models"),
    EndpointProbe("DeepSeek", "文本对话", "POST", "https://api.deepseek.com/chat/completions"),
)


def configure_logging() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("dongclaw.probe-model-endpoints")
    logger.setLevel(logging.INFO)
    if logger.handlers:
        return logger
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        logger.addHandler(handler)
    return logger


LOGGER = configure_logging()


def response_excerpt(value: bytes) -> str:
    text = value.decode("utf-8", errors="replace").replace("\r", " ").replace("\n", " ")
    return " ".join(text.split())[:500]


def probe(endpoint: EndpointProbe, timeout_seconds: int) -> ProbeResult:
    body = None if endpoint.method == "GET" else b"{}"
    request = urllib.request.Request(
        endpoint.url,
        data=body,
        headers={"Accept": "application/json", "Content-Type": "application/json"},
        method=endpoint.method,
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout_seconds) as response:
            return ProbeResult(
                endpoint.provider, endpoint.capability, endpoint.method, endpoint.url,
                True, response.status, response.headers.get_content_type(),
                response_excerpt(response.read()),
            )
    except urllib.error.HTTPError as error:
        return ProbeResult(
            endpoint.provider, endpoint.capability, endpoint.method, endpoint.url,
            True, error.code, error.headers.get_content_type(),
            response_excerpt(error.read()),
        )
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        return ProbeResult(
            endpoint.provider, endpoint.capability, endpoint.method, endpoint.url,
            False, None, None, f"{type(error).__name__}: {error}",
        )


def run(timeout_seconds: int) -> int:
    with ThreadPoolExecutor(max_workers=len(PROBES)) as executor:
        results = tuple(executor.map(
            lambda endpoint: probe(endpoint, timeout_seconds), PROBES))
    REPORT_PATH.parent.mkdir(parents=True, exist_ok=True)
    REPORT_PATH.write_text(
        json.dumps([asdict(result) for result in results], ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    for result in results:
        LOGGER.info(
            "%s %s %s -> reachable=%s status=%s",
            result.provider, result.capability, result.url, result.reachable, result.status,
        )
    LOGGER.info("端点探测报告：%s", REPORT_PATH)
    return 0 if all(result.reachable for result in results) else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="探测国产模型公开 API 端点，不携带密钥且不触发计费")
    parser.add_argument("--timeout", type=int, default=15)
    arguments = parser.parse_args()
    if arguments.timeout < 1 or arguments.timeout > 60:
        parser.error("--timeout 必须在 1 到 60 秒之间")
    return run(arguments.timeout)


if __name__ == "__main__":
    raise SystemExit(main())
