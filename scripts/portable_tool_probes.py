from __future__ import annotations

import json
import os
import subprocess
from dataclasses import dataclass
from pathlib import Path, PurePosixPath
from typing import Final, TypedDict, cast


REGISTRY_FILE: Final[str] = "tool-probes.json"
ALLOWED_CHECK_KEYS: Final[frozenset[str]] = frozenset((
    "PYTHON_RUNTIME", "RIPGREP", "OFFICE_PYTHON_PACKAGES", "MEDIA_TOOLS",
))


class ProbeData(TypedDict):
    id: str
    label: str
    roots: list[str]
    localCheckKey: str
    executable: str
    arguments: list[str]
    expectedOutput: str
    successDetail: str


class RegistryData(TypedDict):
    version: int
    probes: list[ProbeData]


@dataclass(frozen=True)
class ToolProbe:
    identifier: str
    label: str
    roots: tuple[str, ...]
    local_check_key: str
    executable: str
    arguments: tuple[str, ...]
    expected_output: str
    success_detail: str


@dataclass(frozen=True)
class ProbeResult:
    probe: ToolProbe
    first_line: str


def load_tool_probes(tools: Path) -> tuple[ToolProbe, ...]:
    path = tools / REGISTRY_FILE
    data = cast(RegistryData, json.loads(path.read_text(encoding="utf-8")))
    if data.get("version") != 1 or not isinstance(data.get("probes"), list):
        raise RuntimeError(f"U 盘工具探针注册表格式无效：{path}")
    probes = tuple(_parse_probe(item) for item in data["probes"])
    if not probes:
        raise RuntimeError("U 盘工具探针注册表为空")
    identifiers = [probe.identifier for probe in probes]
    if len(identifiers) != len(set(identifiers)):
        raise RuntimeError("U 盘工具探针编号重复")
    _verify_directory_coverage(tools, probes)
    return probes


def verify_tool_probes(tools: Path) -> tuple[ProbeResult, ...]:
    probes = load_tool_probes(tools)
    environment = _portable_environment(tools)
    results: list[ProbeResult] = []
    for probe in probes:
        executable = _inside_tools(tools, probe.executable)
        arguments = tuple(_expand(argument, tools) for argument in probe.arguments)
        process = subprocess.run(
            (str(executable), *arguments), cwd=tools.parent, env=environment,
            text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            encoding="utf-8", errors="replace", timeout=20, check=False,
        )
        output = process.stdout.strip()
        if process.returncode != 0:
            raise RuntimeError(
                f"U 盘工具探针执行失败：{probe.label}，退出码 {process.returncode}，{output}")
        if probe.expected_output not in output:
            raise RuntimeError(
                f"U 盘工具探针输出不符合要求：{probe.label}，缺少 {probe.expected_output}")
        first_line = output.splitlines()[0] if output else probe.success_detail
        results.append(ProbeResult(probe, first_line))
    return tuple(results)


def _parse_probe(data: ProbeData) -> ToolProbe:
    required_strings = (
        data.get("id"), data.get("label"), data.get("localCheckKey"),
        data.get("executable"), data.get("expectedOutput"), data.get("successDetail"),
    )
    if any(not isinstance(value, str) or not value.strip() for value in required_strings):
        raise RuntimeError("U 盘工具探针包含空字段")
    roots = data.get("roots")
    arguments = data.get("arguments")
    if not isinstance(roots, list) or not all(isinstance(value, str) for value in roots):
        raise RuntimeError(f"U 盘工具探针 roots 无效：{data.get('id')}")
    if not isinstance(arguments, list) or not all(isinstance(value, str) for value in arguments):
        raise RuntimeError(f"U 盘工具探针 arguments 无效：{data.get('id')}")
    key = data["localCheckKey"]
    if key not in ALLOWED_CHECK_KEYS:
        raise RuntimeError(f"U 盘工具探针自检项目无效：{key}")
    _relative_path(data["executable"])
    for root in roots:
        _relative_path(root)
    return ToolProbe(
        identifier=data["id"], label=data["label"], roots=tuple(roots),
        local_check_key=key, executable=data["executable"],
        arguments=tuple(arguments), expected_output=data["expectedOutput"],
        success_detail=data["successDetail"],
    )


def _verify_directory_coverage(tools: Path, probes: tuple[ToolProbe, ...]) -> None:
    actual = {path.name for path in tools.iterdir() if path.is_dir()}
    registered = {root for probe in probes for root in probe.roots}
    if actual != registered:
        missing = sorted(actual - registered)
        stale = sorted(registered - actual)
        raise RuntimeError(f"U 盘工具目录与探针注册不一致：未登记={missing}，不存在={stale}")


def _relative_path(value: str) -> PurePosixPath:
    path = PurePosixPath(value)
    if path.is_absolute() or not path.parts or ".." in path.parts:
        raise RuntimeError(f"U 盘工具探针路径无效：{value}")
    return path


def _inside_tools(tools: Path, relative: str) -> Path:
    target = tools.joinpath(*_relative_path(relative).parts).resolve(strict=True)
    root = tools.resolve(strict=True)
    if root not in target.parents:
        raise RuntimeError(f"U 盘工具探针路径越界：{relative}")
    return target


def _expand(value: str, tools: Path) -> str:
    return value.replace("{tools}", str(tools.resolve())).replace("/", os.sep)


def _portable_environment(tools: Path) -> dict[str, str]:
    system_root = os.environ.get("SystemRoot", r"C:\Windows")
    temp = str((tools.parent / "dongclaw-data" / "temp").resolve())
    Path(temp).mkdir(parents=True, exist_ok=True)
    return {
        "SystemRoot": system_root,
        "WINDIR": os.environ.get("WINDIR", system_root),
        "TEMP": temp,
        "TMP": temp,
        "PATH": os.pathsep.join((
            str(tools / "python"), str(tools / "rg"), str(tools / "ffmpeg" / "bin"),
        )),
        "PYTHONNOUSERSITE": "1",
        "PYTHONDONTWRITEBYTECODE": "1",
        "PYTHONUTF8": "1",
    }
