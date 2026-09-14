from __future__ import annotations

import argparse
import csv
import hashlib
import json
import logging
import mimetypes
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from dataclasses import dataclass
from http.cookiejar import CookieJar
from pathlib import Path
from typing import Final, TypeAlias

ROOT: Final[Path] = Path(__file__).resolve().parents[1]
ASSETS: Final[Path] = ROOT / "assets"
SKILL_ROOT: Final[Path] = ASSETS / "official-skills"
CATALOG: Final[Path] = SKILL_ROOT / "catalog.csv"
LOG_PATH: Final[Path] = ROOT / "logs" / "configure-official-assistants.log"
CODE_PATTERN: Final[re.Pattern[str]] = re.compile(r"[A-Z][A-Z0-9_]{1,31}")
COMMIT_PATTERN: Final[re.Pattern[str]] = re.compile(r"[0-9a-f]{40}")

JsonScalar: TypeAlias = str | int | float | bool | None
JsonValue: TypeAlias = JsonScalar | list["JsonValue"] | dict[str, "JsonValue"]


@dataclass(frozen=True)
class AssistantSpec:
    slug: str
    code: str
    name: str
    avatar: Path
    scene_code: str
    billing_rule_key: str
    sort_order: int
    skill_dirs: tuple[str, ...]

    @property
    def skill_files(self) -> tuple[Path, ...]:
        return tuple(
            SKILL_ROOT / item.removeprefix("@") / "SKILL.md"
            if item.startswith("@")
            else SKILL_ROOT / self.slug / item / "SKILL.md"
            for item in self.skill_dirs
        )


@dataclass(frozen=True)
class SkillMetadata:
    values: dict[str, str]
    instruction: str


def configure_logging() -> logging.Logger:
    LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("dongclaw.official-assistants")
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


def load_catalog() -> tuple[AssistantSpec, ...]:
    with CATALOG.open("r", encoding="utf-8-sig", newline="") as source:
        rows = list(csv.reader(source))
    if not rows or rows[0] != [
        "assistant_slug", "assistant_code", "display_name", "avatar",
        "scene_code", "billing_rule_key", "sort_order", "skill_dirs",
    ]:
        raise ValueError("官方 dong虾目录表头无效")
    result: list[AssistantSpec] = []
    for line_number, row in enumerate(rows[1:], start=2):
        if len(row) != 8:
            raise ValueError(f"官方 dong虾目录第 {line_number} 行字段数无效")
        slug, code, name, avatar, scene, billing, sort_order, skill_dirs = row
        result.append(AssistantSpec(
            slug, code, name, ASSETS / avatar, scene, billing, int(sort_order),
            tuple(item for item in skill_dirs.split("|") if item),
        ))
    return tuple(result)


def parse_skill(path: Path) -> SkillMetadata:
    source = path.read_text(encoding="utf-8").strip()
    parts = re.split(r"(?m)^---\s*$", source, maxsplit=2)
    if len(parts) != 3 or parts[0].strip():
        raise ValueError(f"{path} 必须以 YAML 元数据区开始和结束")
    values: dict[str, str] = {}
    for line in parts[1].splitlines():
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        key, separator, value = line.partition(":")
        if not separator or not re.fullmatch(r"[A-Za-z][A-Za-z0-9_-]*", key.strip()):
            raise ValueError(f"{path} 包含无效元数据行：{line}")
        values[key.strip().lower()] = value.strip().strip("\"'")
    return SkillMetadata(values, parts[2].strip())


def validate_catalog(specs: tuple[AssistantSpec, ...]) -> None:
    if len(specs) != 10:
        raise ValueError(f"官方 dong虾数量应为 10，实际为 {len(specs)}")
    codes: set[str] = set()
    names: set[str] = set()
    total_skills = 0
    for spec in specs:
        if not CODE_PATTERN.fullmatch(spec.code) or spec.code in codes:
            raise ValueError(f"助手代码无效或重复：{spec.code}")
        if spec.name in names or not spec.avatar.is_file():
            raise ValueError(f"助手名称重复或头像缺失：{spec.name} / {spec.avatar}")
        if not 1 <= len(spec.skill_files) <= 20:
            raise ValueError(f"{spec.name} 的 Skill 数量必须在 1 到 20 之间")
        codes.add(spec.code)
        names.add(spec.name)
        combined_length = 0
        for index, path in enumerate(spec.skill_files):
            if not path.is_file():
                raise ValueError(f"Skill 文件缺失：{path}")
            parsed = parse_skill(path)
            required = ("name", "description", "source", "source_commit", "source_path", "license")
            missing = [key for key in required if not parsed.values.get(key)]
            if missing:
                raise ValueError(f"{path} 缺少元数据：{', '.join(missing)}")
            if not COMMIT_PATTERN.fullmatch(parsed.values["source_commit"]):
                raise ValueError(f"{path} 的 source_commit 无效")
            if not parsed.values["source"].startswith("https://github.com/"):
                raise ValueError(f"{path} 的 source 必须是 GitHub HTTPS 地址")
            if not parsed.instruction or len(parsed.instruction) > 20_000:
                raise ValueError(f"{path} 的正文为空或超过 20000 字符")
            if index == 0:
                if parsed.values.get("code") != spec.code:
                    raise ValueError(f"{path} 的 code 与目录不一致")
                if parsed.values.get("name") != spec.name or not parsed.values.get("greeting"):
                    raise ValueError(f"{path} 的名称或欢迎语无效")
                combined_length += len(parsed.instruction)
            else:
                combined_length += len(parsed.instruction) + len(parsed.values["name"]) + 16
        if combined_length > 50_000:
            raise ValueError(f"{spec.name} 的合并指令超过 50000 字符")
        total_skills += len(spec.skill_files)
        LOGGER.info("配置校验通过：%s（%s 个 Skill）", spec.name, len(spec.skill_files))
    if total_skills != 44:
        raise ValueError(f"内置 Skill 总数应为 44，实际为 {total_skills}")
    LOGGER.info("十只官方 dong虾配置校验通过，共 %s 个 Skill", total_skills)


def expect_mapping(value: JsonValue, context: str) -> dict[str, JsonValue]:
    if not isinstance(value, dict):
        raise ValueError(f"{context} 返回格式无效")
    return value


class AdminApi:
    def __init__(self, base_url: str, username: str, password: str) -> None:
        self.base_url = base_url.rstrip("/")
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(CookieJar()))
        response = self.json_request("POST", "/api/admin/v1/auth/login", {
            "username": username, "password": password,
        })
        data = expect_mapping(expect_mapping(response, "登录响应").get("data"), "登录数据")
        token = data.get("accessToken")
        if not isinstance(token, str) or not token:
            raise ValueError("管理员登录响应缺少 accessToken")
        self.token = token

    def json_request(self, method: str, path: str, body: JsonValue | None = None) -> JsonValue:
        payload = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers = {"Accept": "application/json"}
        if payload is not None:
            headers["Content-Type"] = "application/json; charset=utf-8"
        if hasattr(self, "token"):
            headers["Authorization"] = f"Bearer {self.token}"
        request = urllib.request.Request(self.base_url + path, payload, headers, method=method)
        return self._open_json(request)

    def import_draft(self, spec: AssistantSpec) -> JsonValue:
        boundary = "dongclaw-" + uuid.uuid4().hex
        fields = (
            ("sceneCode", spec.scene_code),
            ("billingRuleKey", spec.billing_rule_key),
            ("sortOrder", str(spec.sort_order)),
        )
        body = bytearray()
        for key, value in fields:
            body.extend(multipart_field(boundary, key, value))
        for path in spec.skill_files:
            body.extend(multipart_file(boundary, "skillFiles", path, "text/markdown"))
        body.extend(multipart_file(boundary, "avatar", spec.avatar, mimetypes.guess_type(spec.avatar)[0] or "image/png"))
        body.extend(f"--{boundary}--\r\n".encode("ascii"))
        request = urllib.request.Request(
            self.base_url + "/api/admin/v1/official-assistants/import",
            bytes(body), {
                "Accept": "application/json",
                "Authorization": f"Bearer {self.token}",
                "Content-Type": f"multipart/form-data; boundary={boundary}",
            }, method="POST",
        )
        return self._open_json(request)

    def _open_json(self, request: urllib.request.Request) -> JsonValue:
        try:
            with self.opener.open(request, timeout=120) as response:
                return json.loads(response.read().decode("utf-8"))
        except urllib.error.HTTPError as error:
            detail = error.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"HTTP {error.code} {request.full_url}: {detail}") from error


def multipart_field(boundary: str, name: str, value: str) -> bytes:
    return (
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"{name}\"\r\n\r\n"
        f"{value}\r\n"
    ).encode("utf-8")


def multipart_file(boundary: str, name: str, path: Path, media_type: str) -> bytes:
    header = (
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"{name}\"; "
        f"filename=\"{'SKILL.md' if name == 'skillFiles' else path.name}\"\r\n"
        f"Content-Type: {media_type}\r\n\r\n"
    ).encode("utf-8")
    return header + path.read_bytes() + b"\r\n"


def import_drafts(specs: tuple[AssistantSpec, ...], base_url: str) -> None:
    username = os.environ.get("DONGCLAW_ADMIN_USERNAME", "").strip()
    password = os.environ.get("DONGCLAW_ADMIN_PASSWORD", "")
    if not username or not password:
        raise ValueError("导入需要 DONGCLAW_ADMIN_USERNAME 和 DONGCLAW_ADMIN_PASSWORD")
    api = AdminApi(base_url, username, password)
    for spec in specs:
        response = expect_mapping(api.import_draft(spec), f"{spec.name} 导入响应")
        data = expect_mapping(response.get("data"), f"{spec.name} 导入数据")
        LOGGER.info(
            "草稿导入完成：%s code=%s assistantId=%s skillCount=%s",
            spec.name, data.get("code"), data.get("assistantId"), data.get("builtInSkillCount"),
        )


def main() -> int:
    parser = argparse.ArgumentParser(description="校验或导入官方十只 dong虾内置 Skill")
    parser.add_argument("command", choices=("validate", "import-drafts"))
    parser.add_argument("--api-base", default="http://127.0.0.1:18080")
    arguments = parser.parse_args()
    try:
        specs = load_catalog()
        validate_catalog(specs)
        if arguments.command == "import-drafts":
            import_drafts(specs, arguments.api_base)
        return 0
    except (OSError, ValueError, RuntimeError) as error:
        LOGGER.error("官方 dong虾配置失败：%s", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
