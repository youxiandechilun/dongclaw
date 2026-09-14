from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Final, TypedDict, cast


class InputDocument(TypedDict):
    content: str


class WorkbookSheet(TypedDict):
    name: str
    rows: list[list[str | int | float | bool | None]]


class WorkbookDocument(TypedDict):
    sheets: list[WorkbookSheet]


class Slide(TypedDict):
    title: str
    bullets: list[str]


class PresentationDocument(TypedDict):
    slides: list[Slide]


MAX_SOURCE_BYTES: Final = 16 * 1024 * 1024
HEADING_PATTERN: Final = re.compile(r"^(#{1,6})\s+(.+)$")
LIST_PATTERN: Final = re.compile(r"^\s*[-*+]\s+(.+)$")
NUMBERED_PATTERN: Final = re.compile(r"^\s*\d+[.)]\s+(.+)$")


def arguments() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="dongclaw U 盘成果生成器")
    parser.add_argument("--input", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    return parser.parse_args()


def read_source(path: Path) -> str:
    if path.stat().st_size > MAX_SOURCE_BYTES:
        raise ValueError("成果源内容超过 16 MB")
    payload = cast(InputDocument, json.loads(path.read_text(encoding="utf-8")))
    content = payload.get("content")
    if not isinstance(content, str) or not content.strip():
        raise ValueError("成果源内容为空")
    return content


def markdown_lines(content: str) -> list[tuple[str, int, str]]:
    result: list[tuple[str, int, str]] = []
    for raw in content.replace("\r\n", "\n").split("\n"):
        line = raw.rstrip()
        heading = HEADING_PATTERN.match(line)
        bullet = LIST_PATTERN.match(line)
        numbered = NUMBERED_PATTERN.match(line)
        if heading:
            result.append(("heading", len(heading.group(1)), heading.group(2)))
        elif bullet:
            result.append(("bullet", 0, bullet.group(1)))
        elif numbered:
            result.append(("numbered", 0, numbered.group(1)))
        else:
            result.append(("paragraph", 0, line))
    return result


def create_docx(content: str, output: Path) -> None:
    from docx import Document
    from docx.enum.text import WD_LINE_SPACING
    from docx.oxml.ns import qn
    from docx.shared import Cm, Pt

    document = Document()
    section = document.sections[0]
    section.top_margin = section.bottom_margin = Cm(2.54)
    section.left_margin = section.right_margin = Cm(2.54)
    normal = document.styles["Normal"]
    normal.font.name = "宋体"
    normal._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
    normal.font.size = Pt(12)
    normal.paragraph_format.line_spacing_rule = WD_LINE_SPACING.ONE_POINT_FIVE
    for kind, level, text in markdown_lines(content):
        if kind == "heading":
            paragraph = document.add_heading(text, level=min(level, 6))
        elif kind == "bullet":
            paragraph = document.add_paragraph(text, style="List Bullet")
        elif kind == "numbered":
            paragraph = document.add_paragraph(text, style="List Number")
        else:
            paragraph = document.add_paragraph(text)
        for run in paragraph.runs:
            run.font.name = "宋体"
            run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
    document.core_properties.title = output.stem
    document.core_properties.subject = "由 dongclaw 生成并保存在授权 U 盘"
    document.save(output)


def wrap_text(value: str, width: int = 42) -> list[str]:
    if not value:
        return [""]
    return [value[index:index + width] for index in range(0, len(value), width)]


def create_pdf(content: str, output: Path) -> None:
    from reportlab.lib.pagesizes import A4
    from reportlab.pdfbase import pdfmetrics
    from reportlab.pdfbase.cidfonts import UnicodeCIDFont
    from reportlab.pdfgen.canvas import Canvas

    pdfmetrics.registerFont(UnicodeCIDFont("STSong-Light"))
    canvas = Canvas(str(output), pagesize=A4, pageCompression=1)
    width, height = A4
    y = height - 64
    for kind, level, text in markdown_lines(content):
        size = 18 - min(level, 5) if kind == "heading" else 11
        prefix = "• " if kind == "bullet" else ""
        for line in wrap_text(prefix + text, 38 if size > 13 else 48):
            if y < 56:
                canvas.showPage()
                y = height - 64
            canvas.setFont("STSong-Light", size)
            canvas.drawString(56, y, line)
            y -= size * 1.65
        if not text:
            y -= 6
    canvas.setTitle(output.stem)
    canvas.save()


def create_xlsx(content: str, output: Path) -> None:
    from openpyxl import Workbook
    from openpyxl.styles import Alignment, Font, PatternFill
    from openpyxl.utils import get_column_letter

    payload = cast(WorkbookDocument, json.loads(content))
    sheets = payload.get("sheets")
    if not isinstance(sheets, list) or not sheets:
        raise ValueError("Excel 内容必须包含至少一个工作表")
    workbook = Workbook()
    workbook.remove(workbook.active)
    for source in sheets[:20]:
        name = str(source.get("name") or "工作表")[:31]
        rows = source.get("rows")
        if not isinstance(rows, list):
            raise ValueError("Excel 工作表 rows 必须是二维数组")
        sheet = workbook.create_sheet(name)
        for row in rows[:100_000]:
            if not isinstance(row, list):
                raise ValueError("Excel 每一行必须是数组")
            sheet.append(row[:500])
        sheet.freeze_panes = "A2" if len(rows) > 1 else None
        for cell in sheet[1]:
            cell.font = Font(bold=True, color="FFFFFF")
            cell.fill = PatternFill("solid", fgColor="4F6F64")
            cell.alignment = Alignment(horizontal="center")
        for column in range(1, min(sheet.max_column, 100) + 1):
            values = [str(sheet.cell(row, column).value or "") for row in range(1, min(sheet.max_row, 200) + 1)]
            sheet.column_dimensions[get_column_letter(column)].width = min(40, max(10, max(map(len, values), default=10) + 2))
    workbook.save(output)


def create_pptx(content: str, output: Path) -> None:
    from pptx import Presentation

    payload = cast(PresentationDocument, json.loads(content))
    slides = payload.get("slides")
    if not isinstance(slides, list) or not slides:
        raise ValueError("PPT 内容必须包含至少一页幻灯片")
    presentation = Presentation()
    for source in slides[:100]:
        slide = presentation.slides.add_slide(presentation.slide_layouts[1])
        slide.shapes.title.text = str(source.get("title") or "未命名页面")
        bullets = source.get("bullets")
        if not isinstance(bullets, list):
            raise ValueError("每页 PPT 的 bullets 必须是字符串数组")
        frame = slide.placeholders[1].text_frame
        frame.clear()
        for index, bullet in enumerate(bullets[:30]):
            paragraph = frame.paragraphs[0] if index == 0 else frame.add_paragraph()
            paragraph.text = str(bullet)
    presentation.save(output)


def main() -> int:
    options = arguments()
    content = read_source(options.input)
    output = options.output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    if output.exists():
        raise FileExistsError(f"目标文件已存在：{output}")
    handlers = {
        ".docx": create_docx,
        ".pdf": create_pdf,
        ".xlsx": create_xlsx,
        ".pptx": create_pptx,
    }
    handler = handlers.get(output.suffix.lower())
    if handler is None:
        raise ValueError(f"成果生成器不支持格式：{output.suffix}")
    handler(content, output)
    if not output.is_file() or output.stat().st_size == 0:
        raise RuntimeError("成果生成失败，目标文件为空")
    print(json.dumps({"path": str(output), "sizeBytes": output.stat().st_size}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

