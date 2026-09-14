import { protocol } from 'electron'
import type { PortableLayout } from '../self-check/types'
import { readSessionMaterial } from '../session-materials'

const SCHEME = 'dongclaw-material'

export function registerMaterialSchemePrivileges(): void {
  protocol.registerSchemesAsPrivileged([{
    scheme: SCHEME,
    privileges: { standard: true, secure: true, stream: true, supportFetchAPI: true },
  }])
}

export function registerMaterialContentProtocol(layout: PortableLayout): void {
  protocol.handle(SCHEME, async (request) => {
    try {
      const url = new URL(request.url)
      const segments = url.pathname.split('/').filter(Boolean).map(decodeURIComponent)
      if (url.hostname !== 'content' || segments.length !== 2) return failure('图片资料地址无效。')
      const material = await readSessionMaterial(layout, segments[0]!, segments[1]!)
      return new Response(Uint8Array.from(material.bytes).buffer, {
        status: 200,
        headers: {
          'Cache-Control': 'private, max-age=300',
          'Content-Length': String(material.bytes.byteLength),
          'Content-Type': material.mimeType,
        },
      })
    } catch {
      return failure('图片资料不存在或无法读取。')
    }
  })
}

function failure(message: string): Response {
  return new Response(message, {
    status: 404,
    headers: { 'Content-Type': 'text/plain; charset=utf-8', 'Cache-Control': 'no-store' },
  })
}
