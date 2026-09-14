from __future__ import annotations

import argparse
import base64
import json
from pathlib import Path
from typing import Final, Literal, TypedDict, cast


MAX_INPUT_BYTES: Final = 64 * 1024 * 1024
MAX_TEXT_LENGTH: Final = 4_000
MAX_WORD_BLOCKS: Final = 400
MAX_TABLE_ROWS: Final = 100
MAX_TABLE_COLUMNS: Final = 20
MAX_SHEETS: Final = 12
MAX_SHEET_ROWS: Final = 200
MAX_SHEET_COLUMNS: Final = 30
MAX_SLIDES: Final = 100
MAX_SLIDE_LINES: Final = 80


class WordParagraph(TypedDict):
    type: Literal["PARAGRAPH"]
    text: str
    style: str


class WordTable(TypedDict):
    type: Literal["TABLE"]
    rows: list[list[str]]


class WordPreview(TypedDict):
    kind: Literal["WORD"]
    blocks: list[WordParagraph | WordTable]
    truncated: bool


class WorkbookSheet(TypedDict):
    name: str
    rows: list[list[str]]
    truncated: bool


class WorkbookPreview(TypedDict):
    kind: Literal["EXCEL"]
    sheets: list[WorkbookSheet]
    truncated: bool


class PresentationSlide(TypedDict):
    title: str
    lines: list[str]


class PresentationPreview(TypedDict):
    kind: Literal["PPT"]
    slides: list[PresentationSlide]
    truncated: bool


def arguments() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="dongclaw U 盘办公成果预览提取器")
    parser.add_argument("--input", required=True, type=Path)
    return parser.parse_args()


def display(value: object) -> str:
    if value is None:
        return ""
    return str(value)[:MAX_TEXT_LENGTH]


def word_preview(path: Path) -> WordPreview:
    from docx import Document

    document = Document(path)
    blocks: list[WordParagraph | WordTable] = []
    for paragraph in document.paragraphs[:MAX_WORD_BLOCKS]:
        blocks.append({
            "type": "PARAGRAPH",
            "text": paragraph.text[:MAX_TEXT_LENGTH],
            "style": str(paragraph.style.name if paragraph.style else "Normal")[:80],
        })
    remaining = max(0, MAX_WORD_BLOCKS - len(blocks))
    for table in document.tables[:remaining]:
        rows = [
            [cell.text[:MAX_TEXT_LENGTH] for cell in row.cells[:MAX_TABLE_COLUMNS]]
            for row in table.rows[:MAX_TABLE_ROWS]
        ]
        blocks.append({"type": "TABLE", "rows": rows})
    truncated = len(document.paragraphs) + len(document.tables) > MAX_WORD_BLOCKS
    return {"kind": "WORD", "blocks": blocks, "truncated": truncated}


def workbook_preview(path: Path) -> WorkbookPreview:
    from openpyxl import load_workbook

    workbook = load_workbook(path, read_only=True, data_only=True)
    sheets: list[WorkbookSheet] = []
    try:
        for sheet in workbook.worksheets[:MAX_SHEETS]:
            rows: list[list[str]] = []
            for source in sheet.iter_rows(
                min_row=1, max_row=min(sheet.max_row, MAX_SHEET_ROWS),
                min_col=1, max_col=min(sheet.max_column, MAX_SHEET_COLUMNS),
                values_only=True,
            ):
                row = [display(value) for value in source]
                while row and row[-1] == "":
                    row.pop()
                rows.append(row)
            sheets.append({
                "name": sheet.title,
                "rows": rows,
                "truncated": sheet.max_row > MAX_SHEET_ROWS
                or sheet.max_column > MAX_SHEET_COLUMNS,
            })
        return {
            "kind": "EXCEL",
            "sheets": sheets,
            "truncated": len(workbook.worksheets) > MAX_SHEETS,
        }
    finally:
        workbook.close()


def presentation_preview(path: Path) -> PresentationPreview:
    from pptx import Presentation

    presentation = Presentation(path)
    slides: list[PresentationSlide] = []
    for slide_index, slide in enumerate(presentation.slides):
        if slide_index >= MAX_SLIDES:
            break
        title_shape = slide.shapes.title
        title = title_shape.text.strip()[:MAX_TEXT_LENGTH] if title_shape else "未命名页面"
        lines: list[str] = []
        for shape in slide.shapes:
            if shape == title_shape or not getattr(shape, "has_text_frame", False):
                continue
            text = str(getattr(shape, "text", "")).strip()
            if text:
                lines.extend(line[:MAX_TEXT_LENGTH] for line in text.splitlines() if line.strip())
            if len(lines) >= MAX_SLIDE_LINES:
                break
        slides.append({"title": title, "lines": lines[:MAX_SLIDE_LINES]})
    return {
        "kind": "PPT",
        "slides": slides,
        "truncated": len(presentation.slides) > MAX_SLIDES,
    }


def main() -> int:
    source = cast(Path, arguments().input).resolve()
    if not source.is_file() or source.stat().st_size < 1:
        raise ValueError("成果文件不存在或为空")
    if source.stat().st_size > MAX_INPUT_BYTES:
        raise ValueError("成果文件超过客户端预览限制")
    handlers = {
        ".docx": word_preview,
        ".xlsx": workbook_preview,
        ".pptx": presentation_preview,
    }
    handler = handlers.get(source.suffix.lower())
    if handler is None:
        raise ValueError("该办公文件格式不支持结构化预览")
    payload = json.dumps(handler(source), ensure_ascii=False).encode("utf-8")
    print(base64.b64encode(payload).decode("ascii"))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
