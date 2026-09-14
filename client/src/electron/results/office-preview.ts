import { execFile } from 'node:child_process'
import { resolve, sep } from 'node:path'
import { portableProcessEnvironment } from '../self-check/process-environment'
import type { PortableLayout } from '../self-check/types'
import type {
  PortableOfficePreview, PortablePresentationPreview, PortableWordBlock,
  PortableWordPreview, PortableWorkbookPreview,
} from './types'

const MAX_PREVIEW_OUTPUT_LENGTH = 4 * 1024 * 1024
const BASE64_PATTERN = /^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/

export async function extractOfficePreview(
  layout: PortableLayout,
  target: string,
): Promise<PortableOfficePreview> {
  const executable = resolve(layout.tools, 'python', 'python.exe')
  const script = resolve(layout.tools, 'artifact', 'preview_artifact.py')
  assertToolPath(layout, executable)
  assertToolPath(layout, script)
  const output = await new Promise<string>((resolveOutput, reject) => {
    execFile(executable, ['-I', '-B', script, '--input', target], {
      cwd: layout.root,
      env: portableProcessEnvironment(layout),
      encoding: 'utf8',
      windowsHide: true,
      timeout: 45_000,
      maxBuffer: 4 * 1024 * 1024,
    }, (error, stdout, stderr) => {
      if (error) return reject(new Error(String(stderr || stdout || error.message).trim()))
      resolveOutput(stdout)
    })
  })
  return parsePreview(decodePreview(output))
}

function decodePreview(output: string): unknown {
  const encoded = output.trim()
  if (!encoded) throw new Error('办公文档预览数据为空。')
  if (encoded.length > MAX_PREVIEW_OUTPUT_LENGTH || !BASE64_PATTERN.test(encoded)) {
    throw new Error('办公文档预览数据编码无效。')
  }
  try {
    const json = Buffer.from(encoded, 'base64').toString('utf8')
    return JSON.parse(json) as unknown
  } catch {
    throw new Error('办公文档预览数据编码无效。')
  }
}

function assertToolPath(layout: PortableLayout, path: string): void {
  const toolRoot = `${resolve(layout.tools)}${sep}`.toLowerCase()
  if (!`${path}${sep}`.toLowerCase().startsWith(toolRoot)) {
    throw new Error('拒绝执行 U 盘工具目录之外的办公预览器。')
  }
}

function parsePreview(value: unknown): PortableOfficePreview {
  const source = record(value, '办公预览结果')
  if (source.kind === 'WORD') return word(source)
  if (source.kind === 'EXCEL') return workbook(source)
  if (source.kind === 'PPT') return presentation(source)
  throw new Error('办公预览结果类型无效。')
}

function word(source: Readonly<Record<string, unknown>>): PortableWordPreview {
  const blocks = array(source.blocks, 'Word 内容').map((value): PortableWordBlock => {
    const block = record(value, 'Word 内容块')
    if (block.type === 'PARAGRAPH') {
      return { type: 'PARAGRAPH', text: text(block.text), style: text(block.style) }
    }
    if (block.type === 'TABLE') return { type: 'TABLE', rows: rows(block.rows) }
    throw new Error('Word 内容块类型无效。')
  })
  return { kind: 'WORD', blocks, truncated: boolean(source.truncated) }
}

function workbook(source: Readonly<Record<string, unknown>>): PortableWorkbookPreview {
  const sheets = array(source.sheets, 'Excel 工作表').map((value) => {
    const sheet = record(value, 'Excel 工作表')
    return {
      name: text(sheet.name), rows: rows(sheet.rows), truncated: boolean(sheet.truncated),
    }
  })
  return { kind: 'EXCEL', sheets, truncated: boolean(source.truncated) }
}

function presentation(source: Readonly<Record<string, unknown>>): PortablePresentationPreview {
  const slides = array(source.slides, 'PPT 页面').map((value) => {
    const slide = record(value, 'PPT 页面')
    return { title: text(slide.title), lines: array(slide.lines, 'PPT 正文').map(text) }
  })
  return { kind: 'PPT', slides, truncated: boolean(source.truncated) }
}

function rows(value: unknown): readonly (readonly string[])[] {
  return array(value, '表格').map((row) => array(row, '表格行').map(text))
}

function record(value: unknown, label: string): Readonly<Record<string, unknown>> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    throw new Error(`${label}格式无效。`)
  }
  return value as Readonly<Record<string, unknown>>
}

function array(value: unknown, label: string): readonly unknown[] {
  if (!Array.isArray(value)) throw new Error(`${label}格式无效。`)
  return value
}

function text(value: unknown): string {
  if (typeof value !== 'string') throw new Error('办公预览文字格式无效。')
  return value
}

function boolean(value: unknown): boolean {
  if (typeof value !== 'boolean') throw new Error('办公预览状态格式无效。')
  return value
}
