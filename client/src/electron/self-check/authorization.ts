import type { App } from 'electron'
import { createHash } from 'node:crypto'
import { readFile, stat, statfs } from 'node:fs/promises'
import { join } from 'node:path'
import { fileDigest, readDeliveryManifest, readToolManifest, toolTreeDigest } from './delivery'
import { readPortableDeviceFingerprint } from './portable'
import type { PortableAuthorizationStatus, PortableLayout } from './types'

interface UsbLicense {
  readonly licenseId: string
  readonly volumeFingerprint: string
  readonly issuedAt: string
}

function parseLicense(value: string): UsbLicense {
  const lines = value.replace(/\r/g, '').trim().split('\n')
  if (lines.length !== 5 || lines[0] !== 'DONGCLAW-LICENSE-V1') {
    throw new Error('license.key 格式无效')
  }
  const fields = new Map(lines.slice(1).map((line) => {
    const separator = line.indexOf('=')
    if (separator < 1) throw new Error('license.key 字段格式无效')
    return [line.slice(0, separator), line.slice(separator + 1)]
  }))
  const licenseId = fields.get('license_id') ?? ''
  const volumeFingerprint = fields.get('volume_fingerprint_sha256') ?? ''
  const issuedAt = fields.get('issued_at') ?? ''
  const expectedChecksum = fields.get('checksum_sha256') ?? ''
  if (!/^DCUSB-[A-F0-9]{20}$/.test(licenseId)
    || !/^[0-9a-f]{64}$/.test(volumeFingerprint)
    || Number.isNaN(Date.parse(issuedAt))
    || !/^[0-9a-f]{64}$/.test(expectedChecksum)) {
    throw new Error('license.key 必填字段无效')
  }
  const canonical = `${lines.slice(0, 4).join('\n')}\n`
  const checksum = createHash('sha256').update(canonical, 'utf8').digest('hex')
  if (checksum !== expectedChecksum) throw new Error('license.key 校验和不一致')
  return { licenseId, volumeFingerprint, issuedAt }
}

async function verifyBootstrapPython(layout: PortableLayout, expectedTreeDigest: string): Promise<void> {
  const manifest = await readToolManifest(layout)
  if (manifest.treeSha256 !== expectedTreeDigest || toolTreeDigest(manifest.files) !== expectedTreeDigest) {
    throw new Error('U 盘工具清单摘要无效，不能执行卷指纹探针')
  }
  const python = manifest.files.find((entry) => entry.path.toLowerCase() === 'python/python.exe')
  if (python === undefined) throw new Error('U 盘工具清单缺少 python/python.exe')
  const executable = join(layout.tools, ...python.path.split('/'))
  const information = await stat(executable)
  if (information.size !== python.sizeBytes || await fileDigest(executable) !== python.sha256) {
    throw new Error('U 盘卷指纹探针 Python 完整性校验失败')
  }
}

async function capacity(layout: PortableLayout): Promise<Readonly<{ totalBytes: string; freeBytes: string }>> {
  const information = await statfs(layout.root)
  return {
    totalBytes: String(Number(information.blocks) * Number(information.bsize)),
    freeBytes: String(Number(information.bavail) * Number(information.bsize)),
  }
}

/** 只从当前便携根目录、license.key、交付清单和当前卷指纹计算授权状态。 */
export async function readPortableAuthorization(
  app: App,
  layout: PortableLayout,
): Promise<PortableAuthorizationStatus> {
  const checkedAt = new Date().toISOString()
  const disk = await capacity(layout).catch(() => ({ totalBytes: '0', freeBytes: '0' }))
  if (!app.isPackaged) {
    return {
      authorized: false,
      licenseId: null,
      issuedAt: null,
      portableRoot: layout.root,
      volumeFingerprint: null,
      ...disk,
      checkedAt,
      failureReason: '开发模式不校验 license.key',
    }
  }
  let license: UsbLicense | null = null
  let fingerprint: string | null = null
  try {
    const licensePath = join(layout.root, 'license.key')
    license = parseLicense(await readFile(licensePath, 'utf8'))
    const delivery = await readDeliveryManifest(layout)
    if (await fileDigest(licensePath) !== delivery.licenseSha256) {
      throw new Error('license.key 与 U 盘交付清单不一致')
    }
    if (license.volumeFingerprint !== delivery.volumeFingerprint) {
      throw new Error('license.key 与 U 盘交付卷指纹不一致')
    }
    await verifyBootstrapPython(layout, delivery.toolTreeSha256)
    fingerprint = await readPortableDeviceFingerprint(layout)
    if (fingerprint === null) throw new Error('无法读取当前 U 盘卷指纹')
    if (license.volumeFingerprint !== fingerprint) {
      throw new Error('license.key 与当前 U 盘不匹配')
    }
    return {
      authorized: true,
      licenseId: license.licenseId,
      issuedAt: license.issuedAt,
      portableRoot: layout.root,
      volumeFingerprint: fingerprint,
      ...disk,
      checkedAt,
      failureReason: null,
    }
  } catch (error) {
    return {
      authorized: false,
      licenseId: license?.licenseId ?? null,
      issuedAt: license?.issuedAt ?? null,
      portableRoot: layout.root,
      volumeFingerprint: fingerprint,
      ...disk,
      checkedAt,
      failureReason: error instanceof Error ? error.message : String(error),
    }
  }
}
