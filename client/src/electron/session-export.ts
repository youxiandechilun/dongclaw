import { mkdir, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import type { PortableLayout } from './self-check/types'

const MAX_EXPORT_CHARACTERS = 20_000_000

function validSessionId(value: string): string {
  if (!/^[0-9A-HJKMNP-TV-Z]{26}$/.test(value)) throw new Error('会话标识无效。')
  return value
}

function safeTitle(value: string): string {
  const title = value.trim().replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_').slice(0, 64)
  return title || '未命名会话'
}

function timestamp(): string {
  return new Date().toISOString().replace(/[-:]/g, '').replace(/\.\d{3}Z$/, 'Z')
}

export async function exportSessionMarkdown(
  layout: PortableLayout,
  sessionId: string,
  title: string,
  markdown: string,
): Promise<string> {
  const id = validSessionId(sessionId)
  if (!markdown.trim()) throw new Error('导出内容为空。')
  if (markdown.length > MAX_EXPORT_CHARACTERS) throw new Error('会话内容过长，不能导出。')
  const directory = join(layout.data, 'exports')
  await mkdir(directory, { recursive: true })
  const target = join(directory, `${timestamp()}-${safeTitle(title)}-${id.slice(0, 8)}.md`)
  await writeFile(target, markdown, { encoding: 'utf8', flag: 'wx' })
  return target
}
