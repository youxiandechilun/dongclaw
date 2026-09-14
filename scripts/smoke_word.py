from __future__ import annotations

import argparse
import json
import logging
import re
import threading
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path
from typing import Final, Mapping, TypedDict, cast

from smoke_word_artifact import create_artifact


ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_PATH: Final[Path] = ROOT / "logs" / "smoke-word.log"
PUBLIC_ID: Final = re.compile(r"^[0-9A-HJKMNP-TV-Z]{26}$")


class Envelope(TypedDict):
    code: str
    message: str
    data: object


class AuthData(TypedDict):
    accessToken: str


class AssistantData(TypedDict):
    assistantId: str
    name: str
    avatarUrl: str | None
    enabled: bool


class CatalogData(TypedDict):
    assistants: list[AssistantData]


class SessionData(TypedDict):
    sessionId: str
    title: str
    assistantId: str
    assistantKind: str
    assistantName: str
    assistantAvatarUrl: str | None


class MessageData(TypedDict):
    messageId: str
    role: str
    taskId: str | None
    content: str


class SendData(TypedDict):
    message: MessageData


class TaskData(TypedDict):
    taskId: str
    status: str
    streamingText: str
    streamRevision: int
    failureReason: str | None


class EstimateData(TypedDict):
    totalPoints: str
    balanceSufficient: bool


class ActionData(TypedDict):
    actionId: str
    type: str
    path: str | None
    content: str | None


class BatchData(TypedDict):
    batchId: str
    actions: list[ActionData]


class MessagePage(TypedDict):
    items: list[MessageData]


def configure_logging() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    result = logging.getLogger("dongclaw.smoke-word")
    result.setLevel(logging.INFO)
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    for handler in (logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()):
        handler.setFormatter(formatter)
        result.addHandler(handler)
    return result


LOGGER = configure_logging()


class ApiClient:
    def __init__(self, base_url: str) -> None:
        self.base_url = base_url.rstrip("/")
        self.token = ""

    def request(
            self, method: str, path: str, payload: Mapping[str, object] | None = None,
            idempotency_key: str | None = None, timeout: int = 30) -> object:
        body = None if payload is None else json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers = {
            "Accept": "application/json", "Accept-Language": "zh-CN",
            "X-Client-Version": "0.1.0", "X-Request-Id": str(uuid.uuid4()),
        }
        if body is not None:
            headers["Content-Type"] = "application/json"
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        if idempotency_key:
            headers["Idempotency-Key"] = idempotency_key
        request = urllib.request.Request(self.base_url + path, body, headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                envelope = cast(Envelope, json.loads(response.read().decode("utf-8")))
        except urllib.error.HTTPError as error:
            detail = error.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"{method} {path} HTTP {error.code}: {detail}") from error
        if envelope["code"] != "COMMON_SUCCESS":
            raise RuntimeError(f"{method} {path}: {envelope['code']} {envelope['message']}")
        return envelope["data"]

    def stream(self, task_id: str, phase: str, output: list[tuple[float, str, int]]) -> None:
        request = urllib.request.Request(
            f"{self.base_url}/api/client/v1/tasks/{task_id}/events",
            headers={
                "Accept": "text/event-stream", "Accept-Language": "zh-CN",
                "X-Client-Version": "0.1.0", "X-Request-Id": str(uuid.uuid4()),
                "Authorization": f"Bearer {self.token}",
            },
        )
        started = time.monotonic()
        delta_count = 0
        try:
            with urllib.request.urlopen(request, timeout=600) as response:
                for raw in response:
                    line = raw.decode("utf-8", errors="replace").strip()
                    if not line.startswith("data:"):
                        continue
                    event = cast(Mapping[str, object], json.loads(line[5:].strip()))
                    event_type = str(event.get("type", ""))
                    revision = int(event.get("revision", 0))
                    elapsed = round(time.monotonic() - started, 3)
                    output.append((elapsed, event_type, revision))
                    if event_type == "DELTA":
                        delta_count += 1
                    if event_type != "DELTA" or delta_count == 1 or delta_count % 50 == 0:
                        LOGGER.info(
                            "SSE %s type=%s revision=%s deltaCount=%s elapsed=%.3fs",
                            phase, event_type, revision, delta_count, elapsed)
        except Exception as error:
            LOGGER.error("SSE %s 读取失败：%s", phase, error)


def wait_for_status(client: ApiClient, task_id: str, expected: set[str], timeout: int) -> TaskData:
    deadline = time.monotonic() + timeout
    previous = ""
    while time.monotonic() < deadline:
        task = cast(TaskData, client.request("GET", f"/api/client/v1/tasks/{task_id}"))
        if task["status"] != previous:
            previous = task["status"]
            LOGGER.info("任务状态：%s，流 revision=%s", previous, task["streamRevision"])
        if task["status"] in expected:
            return task
        time.sleep(0.5)
    raise TimeoutError(f"等待任务状态 {sorted(expected)} 超时")


def run(api_base: str, portable_root: Path) -> None:
    client = ApiClient(api_base)
    auth = cast(AuthData, client.request("POST", "/api/client/v1/auth/login/development"))
    client.token = auth["accessToken"]
    catalog = cast(CatalogData, client.request("GET", "/api/client/v1/assistants/official"))
    enabled = [item for item in catalog["assistants"] if item["enabled"]]
    assistant = next((item for item in enabled if item["name"] == "dong文文"), enabled[0])
    session = cast(SessionData, client.request(
        "POST", "/api/client/v1/sessions", {"assistantId": assistant["assistantId"]}))
    if not PUBLIC_ID.fullmatch(session["sessionId"]):
        raise RuntimeError("新会话编号不符合接口契约")
    sent = cast(SendData, client.request(
        "POST", f"/api/client/v1/sessions/{session['sessionId']}/messages",
        {"content": "给我做一个用于验证真实流式生成的工作报告 Word 文档", "materialIds": []},
        str(uuid.uuid4())))
    task = cast(TaskData, client.request(
        "POST", "/api/client/v1/tasks",
        {"sessionId": session["sessionId"], "messageId": sent["message"]["messageId"],
         "localWorkspaceEnabled": True, "mediaInputs": []}, str(uuid.uuid4())))
    estimate = cast(EstimateData, client.request(
        "GET", f"/api/client/v1/tasks/{task['taskId']}/points-estimate"))
    if not estimate["balanceSufficient"]:
        raise RuntimeError("开发账号积分不足，无法进行真实 Word 验证")
    task = cast(TaskData, client.request(
        "POST", f"/api/client/v1/tasks/{task['taskId']}/confirm",
        {"acknowledgedPoints": estimate["totalPoints"]}, str(uuid.uuid4())))
    initial_events: list[tuple[float, str, int]] = []
    initial_stream = threading.Thread(
        target=client.stream, args=(task["taskId"], "正文", initial_events), daemon=True)
    initial_stream.start()
    task = wait_for_status(client, task["taskId"], {"WAITING_LOCAL", "SETTLED", "CANCELLED"}, 480)
    initial_stream.join(timeout=10)
    if task["status"] != "WAITING_LOCAL":
        raise RuntimeError(f"Word 任务未进入本地成果阶段：{task['status']} {task['failureReason']}")
    batch = cast(BatchData, client.request(
        "GET", f"/api/client/v1/tasks/{task['taskId']}/local-actions"))
    if len(batch["actions"]) != 1:
        raise RuntimeError(f"Word 任务本地动作数量异常：{len(batch['actions'])}")
    artifact = create_artifact(portable_root, task, session, batch["actions"][0])
    result = {
        "actionId": batch["actions"][0]["actionId"], "succeeded": True, "exitCode": 0,
        "stdout": json.dumps(artifact, ensure_ascii=False), "stderr": "", "errorMessage": None,
    }
    task = cast(TaskData, client.request(
        "POST", f"/api/client/v1/tasks/{task['taskId']}/local-actions/complete",
        {"batchId": batch["batchId"], "results": [result]}, timeout=30))
    continuation_events: list[tuple[float, str, int]] = []
    continuation_stream = threading.Thread(
        target=client.stream, args=(task["taskId"], "成果确认", continuation_events), daemon=True)
    continuation_stream.start()
    task = wait_for_status(client, task["taskId"], {"SETTLED", "CANCELLED"}, 480)
    continuation_stream.join(timeout=10)
    page = cast(MessagePage, client.request(
        "GET", f"/api/client/v1/sessions/{session['sessionId']}/messages?pageSize=100"))
    assistant_messages = [item for item in page["items"] if item["role"] == "ASSISTANT"]
    delta_events = [item for item in initial_events if item[1] == "DELTA"]
    if task["status"] != "SETTLED" or task["failureReason"]:
        raise RuntimeError(f"Word 任务最终失败：{task['status']} {task['failureReason']}")
    if not delta_events or task["streamRevision"] <= 0:
        raise RuntimeError("没有收到真实 SSE DELTA，不能判定为流式返回")
    if not assistant_messages:
        raise RuntimeError("任务完成后会话中没有持久化助手消息")
    LOGGER.info(
        "真实 Word 验证通过：taskId=%s，正文 DELTA=%s，最终 revision=%s，会话助手消息=%s，成果=%s",
        task["taskId"], len(delta_events), task["streamRevision"], len(assistant_messages), artifact["localPath"])


def main() -> int:
    parser = argparse.ArgumentParser(description="真实流式 Word 生成验收")
    parser.add_argument("--api-base", default="http://127.0.0.1:18080")
    parser.add_argument("--portable-root", type=Path, default=Path("H:/dongclaw"))
    arguments = parser.parse_args()
    run(arguments.api_base, arguments.portable_root.resolve(strict=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
