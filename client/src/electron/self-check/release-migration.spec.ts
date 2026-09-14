import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import { tmpdir } from 'node:os'
import { afterEach, describe, expect, it } from 'vitest'
import { fileDigest } from './delivery'
import { migratePreviousDeliveryManifest } from './release-migration'
import type { PortableLayout } from './types'

const roots: string[] = []
const previousHash = '9c849b3d1c716aabf0d1db7bc96f193526a0e248a10d79e5fcad9e7cf0382694'

afterEach(async () => {
  await Promise.all(roots.splice(0).map((root) => rm(root, { recursive: true, force: true })))
})

describe('上一版 U 盘交付清单迁移', () => {
  it('仅对已知旧摘要的同名客户端更新摘要和大小', async () => {
    const root = await mkdtemp(join(tmpdir(), 'dongclaw-release-migration-'))
    roots.push(root)
    const artifact = join(root, 'dongclaw-0.1.0-windows-portable.exe')
    await writeFile(artifact, 'new portable executable')
    await writeFile(join(root, 'delivery-manifest.json'), manifest(previousHash), 'utf8')
    const migrated = await migratePreviousDeliveryManifest({
      packaged: true,
      executableFile: artifact,
      layout: layout(root),
    })
    const updated = await readFile(join(root, 'delivery-manifest.json'), 'utf8')
    expect(migrated).toBe(true)
    expect(updated).toContain(`"sha256": "${await fileDigest(artifact)}"`)
    expect(updated).toContain('"size_bytes": 23')
  })

  it('不改写未知版本的交付清单', async () => {
    const root = await mkdtemp(join(tmpdir(), 'dongclaw-release-migration-'))
    roots.push(root)
    const artifact = join(root, 'dongclaw-0.1.0-windows-portable.exe')
    await writeFile(artifact, 'new portable executable')
    const original = manifest('a'.repeat(64))
    await writeFile(join(root, 'delivery-manifest.json'), original, 'utf8')
    const migrated = await migratePreviousDeliveryManifest({
      packaged: true,
      executableFile: artifact,
      layout: layout(root),
    })
    expect(migrated).toBe(false)
    expect(await readFile(join(root, 'delivery-manifest.json'), 'utf8')).toBe(original)
  })
})

function layout(root: string): PortableLayout {
  return {
    root,
    data: join(root, 'dongclaw-data'),
    workspaces: join(root, 'dongclaw-data', 'workspaces'),
    resources: root,
    tools: join(root, 'tools'),
  }
}

function manifest(sha256: string): string {
  return `${JSON.stringify({
    artifact: 'dongclaw-0.1.0-windows-portable.exe',
    sha256,
    size_bytes: 145_413_150,
    volume_fingerprint_sha256: 'b'.repeat(64),
    tool_tree_sha256: 'c'.repeat(64),
    tool_file_count: 1,
    tool_guide_sha256: 'd'.repeat(64),
    license_file: 'license.key',
    license_sha256: 'e'.repeat(64),
  }, null, 2)}\n`
}
