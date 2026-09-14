import { createHash } from 'node:crypto'
import { createReadStream } from 'node:fs'
import { readFile } from 'node:fs/promises'
import { basename, isAbsolute, join } from 'node:path'
import type { PortableLayout } from './types'

export interface DeliveryManifest {
  readonly artifact: string
  readonly sha256: string
  readonly sizeBytes: number
  readonly volumeFingerprint: string
  readonly toolTreeSha256: string
  readonly toolFileCount: number
  readonly toolGuideSha256: string
  readonly licenseFile: 'license.key'
  readonly licenseSha256: string
}

export interface ToolManifestEntry {
  readonly path: string
  readonly sha256: string
  readonly sizeBytes: number
}

export interface ToolManifest {
  readonly treeSha256: string
  readonly files: readonly ToolManifestEntry[]
}

function record(value: unknown, label: string): Readonly<Record<string, unknown>> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    throw new Error(`${label}格式无效`)
  }
  return value as Readonly<Record<string, unknown>>
}

function textField(source: Readonly<Record<string, unknown>>, key: string): string {
  const value = source[key]
  if (typeof value !== 'string' || value.length === 0) throw new Error(`清单字段无效：${key}`)
  return value
}

function hashField(source: Readonly<Record<string, unknown>>, key: string): string {
  const value = textField(source, key)
  if (!/^[0-9a-f]{64}$/.test(value)) throw new Error(`清单摘要无效：${key}`)
  return value
}

function integerField(source: Readonly<Record<string, unknown>>, key: string, allowZero = false): number {
  const value = source[key]
  if (!Number.isSafeInteger(value) || Number(value) < (allowZero ? 0 : 1)) throw new Error(`清单数值无效：${key}`)
  return Number(value)
}

export async function readDeliveryManifest(layout: PortableLayout): Promise<DeliveryManifest> {
  const source = record(JSON.parse(await readFile(join(layout.root, 'delivery-manifest.json'), 'utf8')) as unknown, '交付清单')
  const artifact = textField(source, 'artifact')
  if (isAbsolute(artifact) || basename(artifact) !== artifact || !/^dongclaw-[\w.-]+-windows-portable\.exe$/.test(artifact)) {
    throw new Error('交付清单客户端文件名无效')
  }
  const licenseFile = textField(source, 'license_file')
  if (licenseFile !== 'license.key') throw new Error('交付清单授权文件名必须为 license.key')
  return {
    artifact,
    sha256: hashField(source, 'sha256'),
    sizeBytes: integerField(source, 'size_bytes'),
    volumeFingerprint: hashField(source, 'volume_fingerprint_sha256'),
    toolTreeSha256: hashField(source, 'tool_tree_sha256'),
    toolFileCount: integerField(source, 'tool_file_count'),
    toolGuideSha256: hashField(source, 'tool_guide_sha256'),
    licenseFile,
    licenseSha256: hashField(source, 'license_sha256'),
  }
}

export async function readToolManifest(layout: PortableLayout): Promise<ToolManifest> {
  const source = record(JSON.parse(await readFile(join(layout.root, 'tools-manifest.json'), 'utf8')) as unknown, '工具清单')
  const rawFiles = source.files
  if (!Array.isArray(rawFiles) || rawFiles.length === 0) throw new Error('工具清单文件列表为空')
  const files = rawFiles.map((item) => {
    const entry = record(item, '工具清单条目')
    const path = textField(entry, 'path').replace(/\\/g, '/')
    if (isAbsolute(path) || path.startsWith('/') || path.split('/').includes('..')) {
      throw new Error(`工具清单路径越界：${path}`)
    }
    return {
      path,
      sha256: hashField(entry, 'sha256'),
      sizeBytes: integerField(entry, 'size_bytes', true),
    }
  })
  return { treeSha256: hashField(source, 'tree_sha256'), files }
}

export function toolTreeDigest(files: readonly ToolManifestEntry[]): string {
  const hash = createHash('sha256')
  for (const entry of files) hash.update(`${entry.path}\0${entry.sha256}\0${entry.sizeBytes}\n`, 'utf8')
  return hash.digest('hex')
}

export function fileDigest(path: string): Promise<string> {
  return new Promise((resolveResult, reject) => {
    const hash = createHash('sha256')
    const stream = createReadStream(path)
    stream.on('data', (chunk) => hash.update(chunk))
    stream.on('error', reject)
    stream.on('end', () => resolveResult(hash.digest('hex')))
  })
}
