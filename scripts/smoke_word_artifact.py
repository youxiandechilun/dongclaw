from __future__ import annotations

import json
import logging
import os
import re
import subprocess
import uuid
from datetime import datetime
from pathlib import Path
from typing import Mapping, TypedDict, cast


class TaskRef(TypedDict):
    taskId: str


class SessionRef(TypedDict):
    sessionId: str
    title: str
    assistantId: str
    assistantKind: str
    assistantName: str
    assistantAvatarUrl: str | None


class ActionRef(TypedDict):
    type: str
    path: str | None
    content: str | None


class ResultIndex(TypedDict):
    version: int
    files: list[Mapping[str, object]]


LOGGER = logging.getLogger("dongclaw.smoke-word")


def safe_segment(value: str, fallback: str, maximum: int = 80) -> str:
    cleaned = re.sub(r'[<>:"/\\|?*\x00-\x1f]', "_", value.strip()).rstrip(". ")
    return cleaned[:maximum] or fallback


def available_path(directory: Path, file_name: str) -> Path:
    for sequence in range(1, 1_000):
        suffix = "" if sequence == 1 else f" ({sequence})"
        candidate = directory / f"{Path(file_name).stem}{suffix}{Path(file_name).suffix}"
        if not candidate.exists():
            return candidate
    raise RuntimeError("同名成果文件过多")


def portable_environment(portable_root: Path) -> dict[str, str]:
    tools = portable_root / "tools"
    temporary = portable_root / "dongclaw-data" / "temp"
    temporary.mkdir(parents=True, exist_ok=True)
    result = {
        "PATH": f"{tools / 'python'};{tools / 'rg'}", "PYTHONHOME": str(tools / "python"),
        "PYTHONDONTWRITEBYTECODE": "1", "PYTHONIOENCODING": "utf-8",
        "PYTHONNOUSERSITE": "1", "PYTHONUTF8": "1", "TEMP": str(temporary), "TMP": str(temporary),
    }
    for key in ("SystemRoot", "WINDIR", "ComSpec", "PATHEXT"):
        if os.environ.get(key):
            result[key] = os.environ[key]
    return result


def create_artifact(
        portable_root: Path, task: TaskRef, session: SessionRef,
        action: ActionRef) -> Mapping[str, object]:
    if action["type"] != "CREATE_ARTIFACT" or not action["path"] or action["content"] is None:
        raise RuntimeError("真实 Word 验证未收到有效的 CREATE_ARTIFACT 动作")
    file_name = safe_segment(Path(action["path"]).name, "工作报告.docx", 160)
    if Path(file_name).suffix.lower() != ".docx":
        raise RuntimeError(f"动作成果不是 DOCX：{file_name}")
    now = datetime.now().astimezone()
    results_root = portable_root / "dongclaw-data" / "results"
    directory = results_root / now.strftime("%Y") / now.strftime("%m") / now.strftime("%d") \
        / safe_segment(session["assistantName"], "未命名dong虾") / "Word文档"
    directory.mkdir(parents=True, exist_ok=True)
    target = available_path(directory, file_name)
    temporary = portable_root / "dongclaw-data" / "temp" / f"artifact-{uuid.uuid4()}.json"
    temporary.write_text(json.dumps({"content": action["content"]}, ensure_ascii=False), encoding="utf-8")
    command = [
        str(portable_root / "tools" / "python" / "python.exe"), "-I", "-B",
        str(portable_root / "tools" / "artifact" / "create_artifact.py"),
        "--input", str(temporary), "--output", str(target),
    ]
    try:
        completed = subprocess.run(
            command, cwd=portable_root, env=portable_environment(portable_root),
            check=False, capture_output=True, text=True, encoding="utf-8",
            errors="replace", timeout=120,
        )
    finally:
        temporary.unlink(missing_ok=True)
    if completed.returncode != 0 or not target.is_file() or target.stat().st_size == 0:
        raise RuntimeError((completed.stderr or completed.stdout or "Word 成果生成失败").strip())
    item: Mapping[str, object] = {
        "fileId": str(uuid.uuid4()), "fileName": target.name, "fileKind": "WORD",
        "sizeBytes": str(target.stat().st_size), "thumbnailUrl": None,
        "assistantId": session["assistantId"], "assistantKind": session["assistantKind"],
        "assistantName": session["assistantName"], "assistantAvatarUrl": session["assistantAvatarUrl"],
        "sessionId": session["sessionId"], "sessionTitle": session["title"],
        "taskId": task["taskId"], "consumedPoints": None, "localPath": str(target),
        "durationSeconds": None, "createdAt": now.isoformat(),
    }
    index_path = results_root / ".results-index.json"
    current = cast(ResultIndex, json.loads(index_path.read_text("utf-8"))) \
        if index_path.exists() else {"version": 1, "files": []}
    updated: ResultIndex = {"version": 1, "files": [item, *current.get("files", [])]}
    writing = results_root / ".results-index.json.smoke-writing"
    writing.write_text(json.dumps(updated, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    os.replace(writing, index_path)
    LOGGER.info("真实 Word 成果已生成：%s（%s 字节）", target, target.stat().st_size)
    return item
