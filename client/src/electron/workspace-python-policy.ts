/**
 * 由隔离模式 Python 在执行工作区脚本前安装。审计钩子不能被脚本移除，
 * 用于阻止文件越界、子进程、网络、注册表与本地扩展加载。
 */
export const WORKSPACE_PYTHON_POLICY = String.raw`
import os
import runpy
import sys
from pathlib import Path

workspace = Path(sys.argv[1]).resolve(strict=True)
script = Path(sys.argv[2]).resolve(strict=True)
runtime = Path(sys.executable).resolve(strict=True).parent

def inside(root, target):
    try:
        target.relative_to(root)
        return True
    except ValueError:
        return False

def resolved_path(value):
    if isinstance(value, int):
        return None
    try:
        path = Path(os.fsdecode(value))
    except (TypeError, ValueError):
        return None
    if not path.is_absolute():
        path = Path.cwd() / path
    return path.resolve(strict=False)

def check_path(value, writing=False):
    target = resolved_path(value)
    if target is None or inside(workspace, target):
        return
    if not writing and inside(runtime, target):
        return
    raise PermissionError("Python 任务只能访问当前会话工作区")

blocked_modules = {
    "ctypes", "_ctypes", "socket",
    "multiprocessing", "winreg", "webbrowser"
}
blocked_events = {
    "os.system", "os.startfile", "os.startfile/2", "os.exec",
    "os.posix_spawn", "subprocess.Popen", "socket.__new__",
    "socket.connect", "socket.bind", "ctypes.dlopen"
}
read_path_events = {"os.listdir", "os.scandir", "os.chdir"}
write_path_events = {
    "os.remove", "os.rmdir", "os.mkdir", "os.chmod", "os.truncate",
    "os.utime", "os.symlink", "os.link"
}

def audit(event, args):
    if event in blocked_events or event.startswith("winreg."):
        raise PermissionError("Python 任务不允许启动外部进程、访问网络或系统注册表")
    if event == "import":
        module = str(args[0]).partition(".")[0]
        if module in blocked_modules:
            raise PermissionError("Python 任务不允许加载高风险系统模块")
        filename = resolved_path(args[1]) if len(args) > 1 and args[1] else None
        if filename and inside(workspace, filename) and filename.suffix.lower() in {".pyd", ".dll"}:
            raise PermissionError("Python 任务不允许加载工作区本地扩展")
        return
    if event == "open":
        mode = str(args[1] or "r") if len(args) > 1 else "r"
        flags = args[2] if len(args) > 2 and isinstance(args[2], int) else 0
        write_flags = os.O_WRONLY | os.O_RDWR | os.O_APPEND | os.O_CREAT | os.O_TRUNC
        check_path(args[0], any(marker in mode for marker in "wax+") or bool(flags & write_flags))
        return
    if event in read_path_events and args:
        check_path(args[0])
        return
    if event in write_path_events and args:
        check_path(args[0], True)
        return
    if event in {"os.rename", "os.replace"} and len(args) > 1:
        check_path(args[0], True)
        check_path(args[1], True)

sys.addaudithook(audit)
os.chdir(workspace)
sys.argv = [str(script), *sys.argv[3:]]
runpy.run_path(str(script), run_name="__main__")
`
