from __future__ import annotations

import argparse
import json
import logging
import os
import re
import shutil
import signal
import subprocess
import sys
import zipfile
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Final, Literal, TypedDict

if os.name == "nt":
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")

ROOT: Final[Path] = Path(__file__).resolve().parents[1]
LOG_DIR: Final[Path] = ROOT / "logs"
RUNTIME_DIR: Final[Path] = ROOT / ".runtime"
PROCESS_FILE: Final[Path] = RUNTIME_DIR / "processes.json"
CREDENTIAL_MASTER_KEY_FILE: Final[Path] = RUNTIME_DIR / "secrets" / "credential-master.key"

ServiceName = Literal["backend", "client", "admin"]


class ProcessData(TypedDict):
    service: ServiceName
    pid: int
    started_at: str


@dataclass(frozen=True)
class ServiceCommand:
    name: ServiceName
    directory: Path
    start: tuple[str, ...]
    test: tuple[str, ...]
    build: tuple[str, ...]


SERVICES: Final[dict[ServiceName, ServiceCommand]] = {
    "backend": ServiceCommand(
        name="backend",
        directory=ROOT / "backend",
        start=("mvn", "spring-boot:run"),
        test=("mvn", "test"),
        build=("mvn", "package"),
    ),
    "client": ServiceCommand(
        name="client",
        directory=ROOT / "client",
        start=("npm", "run", "dev"),
        test=("npm", "run", "test"),
        build=("npm", "run", "build"),
    ),
    "admin": ServiceCommand(
        name="admin",
        directory=ROOT / "admin",
        start=("npm", "run", "dev"),
        test=("npm", "run", "test"),
        build=("npm", "run", "build"),
    ),
}

REQUIRED_PATHS: Final[tuple[Path, ...]] = (
    ROOT / "backend" / "pom.xml",
    ROOT / "database" / "migrations" / "001_core_schema.sql",
    ROOT / "client" / "package.json",
    ROOT / "admin" / "package.json",
    ROOT / "docs" / "总体架构" / "总体架构.md",
    ROOT / "scripts" / "manage.py", ROOT / "scripts" / "manage.sh",
    ROOT / "scripts" / "admin.py", ROOT / "scripts" / "admin.sh",
    ROOT / "scripts" / "database.py", ROOT / "scripts" / "database.sh",
)


def configure_logging() -> logging.Logger:
    LOG_DIR.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("dongclaw.manage")
    logger.setLevel(logging.INFO)
    if logger.handlers:
        return logger
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(message)s")
    file_handler = logging.FileHandler(LOG_DIR / "manage.log", encoding="utf-8")
    stream_handler = logging.StreamHandler()
    file_handler.setFormatter(formatter)
    stream_handler.setFormatter(formatter)
    logger.addHandler(file_handler)
    logger.addHandler(stream_handler)
    return logger


LOGGER = configure_logging()


def selected_services(target: str) -> tuple[ServiceCommand, ...]:
    if target == "all":
        return tuple(SERVICES.values())
    service = SERVICES.get(target)
    if service is None:
        raise ValueError(f"未知服务：{target}")
    return (service,)


def read_processes() -> list[ProcessData]:
    if not PROCESS_FILE.exists():
        return []
    raw: object = json.loads(PROCESS_FILE.read_text(encoding="utf-8"))
    if not isinstance(raw, list):
        raise ValueError("进程状态文件格式无效")
    result: list[ProcessData] = []
    for item in raw:
        if not isinstance(item, dict):
            continue
        service = item.get("service")
        pid = item.get("pid")
        started_at = item.get("started_at")
        if service in SERVICES and isinstance(pid, int) and isinstance(started_at, str):
            result.append({"service": service, "pid": pid, "started_at": started_at})
    return result


def write_processes(processes: list[ProcessData]) -> None:
    RUNTIME_DIR.mkdir(parents=True, exist_ok=True)
    PROCESS_FILE.write_text(json.dumps(processes, ensure_ascii=False, indent=2), encoding="utf-8")


def command_environment(service: ServiceName | None = None) -> dict[str, str]:
    environment = os.environ.copy()
    environment["DONGCLAW_LOG_DIR"] = str(LOG_DIR)
    if os.name == "nt" and not environment.get("JAVA_HOME"):
        java_root = Path(environment.get("ProgramFiles", r"C:\Program Files")) / "Java" / "latest"
        java_homes = (
            tuple(path for path in java_root.iterdir() if (path / "bin" / "java.exe").is_file())
            if java_root.exists() else ()
        )
        if java_homes:
            environment["JAVA_HOME"] = str(java_homes[0])
    if service == "backend":
        environment.setdefault("DONGCLAW_DEVELOPMENT_LOGIN_ENABLED", "true")
        if not environment.get("DONGCLAW_CREDENTIAL_MASTER_KEY") and CREDENTIAL_MASTER_KEY_FILE.is_file():
            environment["DONGCLAW_CREDENTIAL_MASTER_KEY"] = (
                CREDENTIAL_MASTER_KEY_FILE.read_text(encoding="ascii").strip()
            )
    return environment


def start_services(target: str) -> int:
    processes = read_processes()
    active_names = {item["service"] for item in processes}
    creation_flags = subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
    for service in selected_services(target):
        if service.name in active_names:
            LOGGER.warning("%s 已存在进程记录，跳过重复启动", service.name)
            continue
        executable = shutil.which(service.start[0])
        if executable is None:
            LOGGER.error("缺少命令：%s", service.start[0])
            return 1
        log_path = LOG_DIR / f"{service.name}.log"
        log_stream = log_path.open("a", encoding="utf-8")
        process = subprocess.Popen(
            (executable, *service.start[1:]),
            cwd=service.directory,
            env=command_environment(service.name),
            stdout=log_stream,
            stderr=subprocess.STDOUT,
            creationflags=creation_flags,
        )
        processes.append(
            {
                "service": service.name,
                "pid": process.pid,
                "started_at": datetime.now().astimezone().isoformat(),
            }
        )
        LOGGER.info("已启动 %s，PID=%s，日志=%s", service.name, process.pid, log_path)
    write_processes(processes)
    return 0


def stop_process(pid: int) -> None:
    if os.name == "nt":
        subprocess.run(("taskkill", "/PID", str(pid), "/T", "/F"), check=False, capture_output=True, text=True)
    else:
        os.kill(pid, signal.SIGTERM)


def stop_services(target: str) -> int:
    selected = {service.name for service in selected_services(target)}
    remaining: list[ProcessData] = []
    for process in read_processes():
        if process["service"] not in selected:
            remaining.append(process)
            continue
        try:
            stop_process(process["pid"])
            LOGGER.info("已停止 %s，PID=%s", process["service"], process["pid"])
        except ProcessLookupError:
            LOGGER.warning("%s 的进程已不存在", process["service"])
    write_processes(remaining)
    return 0


def run_service_command(
    target: str,
    action: Literal["test", "build"],
    test_class: str | None = None,
) -> int:
    for service in selected_services(target):
        command = getattr(service, action)
        if test_class is not None:
            if action != "test" or service.name != "backend":
                LOGGER.error("--test-class 仅支持 backend 测试")
                return 2
            if re.fullmatch(r"[A-Za-z_$][A-Za-z0-9_$.]*(?:#[A-Za-z_$][A-Za-z0-9_$]*)?", test_class) is None:
                LOGGER.error("测试类或方法名称格式无效：%s", test_class)
                return 2
            command = (*command, f"-Dtest={test_class}")
        executable = shutil.which(command[0])
        if executable is None:
            LOGGER.error("%s 缺少命令：%s", service.name, command[0])
            return 1
        LOGGER.info("执行 %s %s", service.name, action)
        result = subprocess.run(
            (executable, *command[1:]),
            cwd=service.directory,
            env=command_environment(),
            check=False,
        )
        if result.returncode != 0:
            LOGGER.error("%s %s 失败，退出码=%s", service.name, action, result.returncode)
            return result.returncode
    return 0


def tool_version(command: str, arguments: tuple[str, ...]) -> bool:
    environment = command_environment()
    executable = shutil.which(command)
    if command == "java" and environment.get("JAVA_HOME"):
        executable = str(Path(environment["JAVA_HOME"]) / "bin" / "java.exe")
    if executable is None:
        LOGGER.warning("工具不可用：%s", command)
        return False
    result = subprocess.run((executable, *arguments), env=environment, capture_output=True, text=True, check=False)
    output = f"{result.stdout}\n{result.stderr}".splitlines()
    meaningful_output = [line.strip() for line in output if line.strip()]
    version = meaningful_output[0] if meaningful_output else "版本未知"
    if result.returncode != 0:
        LOGGER.warning("工具命令执行失败：%s（退出码=%s，%s）", command, result.returncode, version)
        return False
    LOGGER.info("工具可用：%s（%s）", command, version)
    return True


def check_workspace() -> int:
    missing = [path for path in REQUIRED_PATHS if not path.exists()]
    for path in REQUIRED_PATHS:
        LOGGER.info("结构检查：%s %s", "正常" if path.exists() else "缺失", path)
    tool_results = (
        tool_version("python", ("--version",)),
        tool_version("java", ("-version",)),
        tool_version("mvn", ("-version",)),
        tool_version("node", ("--version",)),
        tool_version("npm", ("--version",)),
        tool_version("rg", ("--version",)),
    )
    if missing:
        LOGGER.error("工作区缺少 %s 个必要路径", len(missing))
        return 1
    if not all(tool_results):
        LOGGER.warning("项目结构完整，但部分开发工具尚未安装或未加入 PATH")
    return 0


def export_workspace() -> int:
    export_dir = ROOT / "exports"
    export_dir.mkdir(parents=True, exist_ok=True)
    archive = export_dir / f"dongclaw-source-{datetime.now():%Y%m%d-%H%M%S}.zip"
    excluded = {".git", ".runtime", "dist", "dist-electron", "exports", "logs", "node_modules", "target"}
    with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_DEFLATED) as package:
        for path in ROOT.rglob("*"):
            if path.is_dir() or any(part in excluded for part in path.relative_to(ROOT).parts):
                continue
            package.write(path, path.relative_to(ROOT))
    LOGGER.info("已导出源码包：%s", archive)
    return 0


def generate_contract(target: str) -> int:
    if target != "admin":
        LOGGER.error("暂不支持的契约目标：%s", target)
        return 2
    executable = shutil.which("npm")
    if executable is None:
        LOGGER.error("缺少命令：npm")
        return 1
    LOGGER.info("生成管理员 OpenAPI 契约")
    result = subprocess.run(
        (executable, "run", "generate:api"), cwd=ROOT / "admin",
        env=command_environment(), check=False,
    )
    return result.returncode


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="dongclaw 统一开发管理入口")
    subparsers = parser.add_subparsers(dest="command", required=True)
    subparsers.add_parser("check", help="检查项目结构和基础工具")
    for action in ("start", "stop", "test", "build"):
        action_parser = subparsers.add_parser(action)
        action_parser.add_argument("target", choices=("backend", "client", "admin", "all"))
        if action == "test":
            action_parser.add_argument(
                "--test-class",
                help="仅运行指定的后端 Maven 测试类，可附加 #方法名",
            )
    subparsers.add_parser("export", help="导出不含依赖和日志的源码包")
    contract_parser = subparsers.add_parser("contract", help="生成前端接口契约")
    contract_parser.add_argument("target", choices=("admin",))
    return parser


def main() -> int:
    arguments = build_parser().parse_args()
    if arguments.command == "check":
        return check_workspace()
    if arguments.command == "start":
        return start_services(arguments.target)
    if arguments.command == "stop":
        return stop_services(arguments.target)
    if arguments.command in {"test", "build"}:
        return run_service_command(
            arguments.target,
            arguments.command,
            getattr(arguments, "test_class", None),
        )
    if arguments.command == "export":
        return export_workspace()
    if arguments.command == "contract":
        return generate_contract(arguments.target)
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
