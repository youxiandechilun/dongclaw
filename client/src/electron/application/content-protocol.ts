import { net, protocol } from 'electron'
import { resolve, sep } from 'node:path'
import { pathToFileURL } from 'node:url'

const SCHEME = 'dongclaw-app'
const HOST = 'app'

export const APPLICATION_ORIGIN = `${SCHEME}://${HOST}`
export const APPLICATION_ENTRY_URL = `${APPLICATION_ORIGIN}/index.html`

export function registerApplicationSchemePrivileges(): void {
  protocol.registerSchemesAsPrivileged([{
    scheme: SCHEME,
    privileges: {
      standard: true,
      secure: true,
      stream: true,
      supportFetchAPI: true,
      corsEnabled: true,
    },
  }])
}

export function registerApplicationContentProtocol(distributionDirectory: string): void {
  const root = resolve(distributionDirectory)
  protocol.handle(SCHEME, async (request) => {
    try {
      const url = new URL(request.url)
      if (url.hostname !== HOST) return failure('客户端资源地址无效。')
      const relativePath = decodeURIComponent(url.pathname).replace(/^\/+/, '') || 'index.html'
      const target = resolve(root, relativePath)
      if (target !== root && !target.startsWith(`${root}${sep}`)) {
        return failure('客户端资源路径无效。')
      }
      return net.fetch(pathToFileURL(target).toString())
    } catch {
      return failure('客户端资源不存在或无法读取。')
    }
  })
}

function failure(message: string): Response {
  return new Response(message, {
    status: 404,
    headers: { 'Content-Type': 'text/plain; charset=utf-8', 'Cache-Control': 'no-store' },
  })
}
