import { protocol } from 'electron'
import { open, stat } from 'node:fs/promises'
import { extname } from 'node:path'
import type { PortableResultService } from './service'

const SCHEME = 'dongclaw-result'
const ALLOWED_KINDS = new Set(['IMAGE', 'VIDEO', 'PDF'])

export function registerResultSchemePrivileges(): void {
  protocol.registerSchemesAsPrivileged([{
    scheme: SCHEME,
    privileges: { standard: true, secure: true, stream: true, supportFetchAPI: true },
  }])
}

export function registerResultContentProtocol(service: PortableResultService): void {
  protocol.handle(SCHEME, async (request) => {
    try {
      const url = new URL(request.url)
      if (url.hostname !== 'content') return response('成果地址无效。', 404)
      const fileId = decodeURIComponent(url.pathname.replace(/^\//, ''))
      const item = await service.find(fileId)
      if (!ALLOWED_KINDS.has(item.fileKind)) return response('此成果不能作为媒体读取。', 415)
      const information = await stat(item.localPath)
      const range = parseRange(request.headers.get('range'), information.size)
      const start = range?.start ?? 0
      const end = range?.end ?? information.size - 1
      const length = Math.max(0, end - start + 1)
      const bytes = new Uint8Array(length)
      const handle = await open(item.localPath, 'r')
      try {
        await handle.read(bytes, 0, length, start)
      } finally {
        await handle.close()
      }
      const headers = new Headers({
        'Accept-Ranges': 'bytes',
        'Cache-Control': 'private, max-age=300',
        'Content-Length': String(length),
        'Content-Type': contentType(item.localPath),
      })
      if (range) headers.set('Content-Range', `bytes ${start}-${end}/${information.size}`)
      return new Response(bytes, { status: range ? 206 : 200, headers })
    } catch {
      return response('成果文件不存在或无法读取。', 404)
    }
  })
}

function response(message: string, status: number): Response {
  return new Response(message, {
    status,
    headers: { 'Content-Type': 'text/plain; charset=utf-8', 'Cache-Control': 'no-store' },
  })
}

function parseRange(value: string | null, size: number): { start: number; end: number } | null {
  if (!value) return null
  const match = /^bytes=(\d+)-(\d*)$/.exec(value)
  if (!match?.[1]) return null
  const start = Number(match[1])
  const requestedEnd = match[2] ? Number(match[2]) : size - 1
  if (!Number.isSafeInteger(start) || !Number.isSafeInteger(requestedEnd)
    || start < 0 || start >= size || requestedEnd < start) return null
  return { start, end: Math.min(requestedEnd, size - 1) }
}

function contentType(path: string): string {
  return {
    '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.png': 'image/png',
    '.webp': 'image/webp', '.gif': 'image/gif', '.mp4': 'video/mp4',
    '.webm': 'video/webm', '.pdf': 'application/pdf',
  }[extname(path).toLowerCase()] ?? 'application/octet-stream'
}
