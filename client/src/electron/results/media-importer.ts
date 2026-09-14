import { lookup } from 'node:dns/promises'
import { open, rm } from 'node:fs/promises'
import { isIP } from 'node:net'
import { extname } from 'node:path'

export type GeneratedMediaKind = 'IMAGE' | 'VIDEO'

const MAX_IMAGE_BYTES = 32 * 1024 * 1024
const MAX_VIDEO_BYTES = 512 * 1024 * 1024

export async function importGeneratedMedia(
  target: string,
  sourceUrl: string,
  kind: GeneratedMediaKind,
): Promise<void> {
  const maximum = kind === 'IMAGE' ? MAX_IMAGE_BYTES : MAX_VIDEO_BYTES
  try {
    if (sourceUrl.startsWith('data:')) {
      if (kind !== 'IMAGE') throw new Error('视频成果不接受内嵌 data URL。')
      await writeDataUrl(target, sourceUrl, maximum)
    } else {
      await downloadHttps(target, sourceUrl, maximum)
    }
    await verifySignature(target, kind)
  } catch (error) {
    await rm(target, { force: true })
    throw error
  }
}

async function writeDataUrl(target: string, source: string, maximum: number): Promise<void> {
  const matched = /^data:(image\/(?:png|jpeg|webp|gif));base64,([A-Za-z0-9+/=]+)$/i.exec(source)
  if (!matched) throw new Error('图片生成结果的 data URL 格式无效。')
  const bytes = Buffer.from(matched[2]!, 'base64')
  if (bytes.length < 1 || bytes.length > maximum) throw new Error('图片生成结果大小超出限制。')
  const handle = await open(target, 'wx')
  try { await handle.writeFile(bytes) } finally { await handle.close() }
}

async function downloadHttps(target: string, source: string, maximum: number): Promise<void> {
  const response = await safeFetch(source)
  if (!response.ok || !response.body) {
    throw new Error(`媒体成果下载失败（HTTP ${response.status}）。`)
  }
  const declared = Number(response.headers.get('content-length') ?? '0')
  if (Number.isFinite(declared) && declared > maximum) throw new Error('媒体成果大小超出限制。')
  const handle = await open(target, 'wx')
  const reader = response.body.getReader()
  let written = 0
  try {
    while (true) {
      const chunk = await reader.read()
      if (chunk.done) break
      written += chunk.value.byteLength
      if (written > maximum) throw new Error('媒体成果大小超出限制。')
      await handle.write(chunk.value)
    }
  } finally {
    await reader.cancel().catch(() => undefined)
    await handle.close()
  }
  if (written === 0) throw new Error('媒体成果内容为空。')
}

async function safeFetch(source: string): Promise<Response> {
  let current = source
  for (let redirects = 0; redirects <= 5; redirects += 1) {
    await validateRemoteUrl(current)
    const response = await fetch(current, {
      redirect: 'manual',
      signal: AbortSignal.timeout(180_000),
      headers: { Accept: 'image/*,video/*,application/octet-stream' },
    })
    if (![301, 302, 303, 307, 308].includes(response.status)) return response
    const location = response.headers.get('location')
    await response.body?.cancel()
    if (!location) throw new Error('媒体成果重定向缺少目标地址。')
    current = new URL(location, current).toString()
  }
  throw new Error('媒体成果重定向次数过多。')
}

async function validateRemoteUrl(source: string): Promise<void> {
  const url = new URL(source)
  const host = url.hostname.toLowerCase().replace(/^\[|\]$/g, '')
  if (url.protocol !== 'https:' || url.username || url.password || !host
    || host === 'localhost' || host.endsWith('.local') || privateAddress(host)) {
    throw new Error('媒体成果地址不是允许的公网 HTTPS 地址。')
  }
  if (isIP(host) === 0) {
    const addresses = await lookup(host, { all: true, verbatim: true })
    if (addresses.length === 0 || addresses.some((entry) => privateAddress(entry.address))) {
      throw new Error('媒体成果域名解析到了不允许的网络地址。')
    }
  }
}

function privateAddress(host: string): boolean {
  const normalized = host.toLowerCase()
  if (normalized === '::' || normalized === '::1' || normalized.startsWith('fc')
    || normalized.startsWith('fd') || normalized.startsWith('fe8')
    || normalized.startsWith('fe9') || normalized.startsWith('fea')
    || normalized.startsWith('feb') || normalized.startsWith('::ffff:')) return true
  const match = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(normalized)
  if (!match) return false
  const parts = match.slice(1).map(Number)
  if (parts.some((part) => part > 255)) return true
  return parts[0] === 10 || parts[0] === 127 || parts[0] === 0
    || parts[0] === 169 && parts[1] === 254
    || parts[0] === 172 && parts[1]! >= 16 && parts[1]! <= 31
    || parts[0] === 192 && parts[1] === 168
}

async function verifySignature(target: string, kind: GeneratedMediaKind): Promise<void> {
  const handle = await open(target, 'r')
  const header = Buffer.alloc(16)
  try { await handle.read(header, 0, header.length, 0) } finally { await handle.close() }
  const extension = extname(target).toLowerCase()
  const image = extension === '.jpg' || extension === '.jpeg'
    ? header[0] === 0xff && header[1] === 0xd8 && header[2] === 0xff
    : extension === '.png'
      ? header.subarray(0, 8).equals(Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]))
      : extension === '.webp'
        ? header.subarray(0, 4).toString('ascii') === 'RIFF' && header.subarray(8, 12).toString('ascii') === 'WEBP'
        : extension === '.gif' && header.subarray(0, 3).toString('ascii') === 'GIF'
  const video = extension === '.mp4'
    ? header.subarray(4, 8).toString('ascii') === 'ftyp'
    : extension === '.webm' && header.subarray(0, 4).equals(Buffer.from([0x1a, 0x45, 0xdf, 0xa3]))
  if (kind === 'IMAGE' ? !image : !video) throw new Error('媒体成果内容与声明的文件格式不一致。')
}
