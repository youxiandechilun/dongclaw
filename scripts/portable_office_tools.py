from __future__ import annotations

import json
import shutil
import subprocess
import sys
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Final


@dataclass(frozen=True)
class OfficePackage:
    distribution: str
    version: str
    import_name: str
    purpose: str


@dataclass(frozen=True)
class OfficePackageManifest:
    python: str
    packages: tuple[OfficePackage, ...]


OFFICE_PACKAGES: Final[tuple[OfficePackage, ...]] = (
    OfficePackage("openpyxl", "3.1.5", "openpyxl", "Excel 工作簿读写"),
    OfficePackage("python-docx", "1.2.0", "docx", "Word 文档读写"),
    OfficePackage("python-pptx", "1.0.2", "pptx", "PowerPoint 演示文稿生成"),
    OfficePackage("reportlab", "4.4.4", "reportlab", "中文 PDF 文档生成"),
    OfficePackage("pypdf", "6.16.1", "pypdf", "PDF 合并、拆分与文本提取"),
    OfficePackage("Pillow", "12.3.0", "PIL", "图片读取、转换与基础处理"),
)


def prepare_office_packages(python_directory: Path) -> None:
    site_packages = python_directory / "Lib" / "site-packages"
    if site_packages.exists():
        shutil.rmtree(site_packages)
    site_packages.mkdir(parents=True)
    requirements = [f"{package.distribution}=={package.version}" for package in OFFICE_PACKAGES]
    command = [
        sys.executable, "-m", "pip", "install",
        "--disable-pip-version-check", "--no-compile", "--only-binary=:all:",
        "--platform", "win_amd64", "--implementation", "cp",
        "--python-version", "3.12", "--abi", "cp312",
        "--target", str(site_packages), *requirements,
    ]
    process = subprocess.run(
        command, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        encoding="utf-8", errors="replace", check=False,
    )
    if process.returncode != 0:
        raise RuntimeError(f"办公 Python 包准备失败：\n{process.stdout}")
    _enable_site_packages(python_directory)
    manifest = OfficePackageManifest("3.12.10", OFFICE_PACKAGES)
    (python_directory / "office-packages.json").write_text(
        json.dumps(asdict(manifest), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def verify_office_packages(python_executable: Path) -> str:
    imports = ", ".join(package.import_name for package in OFFICE_PACKAGES)
    process = subprocess.run(
        [str(python_executable), "-I", "-B", "-c", f"import {imports}; print('OFFICE_PACKAGES_OK')"],
        text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        encoding="utf-8", errors="replace", check=False,
    )
    output = process.stdout.strip()
    if process.returncode != 0 or "OFFICE_PACKAGES_OK" not in output:
        raise RuntimeError(f"办公 Python 包导入校验失败：{output}")
    return output


def _enable_site_packages(python_directory: Path) -> None:
    path_file = python_directory / "python312._pth"
    entries = [line.strip() for line in path_file.read_text(encoding="utf-8").splitlines()]
    if "Lib/site-packages" not in entries:
        insert_at = entries.index(".") + 1 if "." in entries else len(entries)
        entries.insert(insert_at, "Lib/site-packages")
    path_file.write_text("\n".join(entries).rstrip() + "\n", encoding="utf-8")
