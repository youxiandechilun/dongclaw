import { readFile, rename, stat, writeFile } from 'node:fs/promises'
import { basename, isAbsolute, join } from 'node:path'
import { fileDigest, readDeliveryManifest } from './delivery'
import type { PortableLayout } from './types'

const PREVIOUS_ARTIFACT_SHA256 = '9c849b3d1c716aabf0d1db7bc96f193526a0e248a10d79e5fcad9e7cf0382694'
const PREVIOUS_ARTIFACT_SIZE = 145_413_150

interface MigrationContext {
  readonly packaged: boolean
  readonly executableFile: string | undefined
  readonly layout: PortableLayout
}

/**
 * 允许上一版正式 U 盘清单一次性迁移到当前客户端摘要。
 *
 * 迁移只接受已知上一版摘要、大小和同名 EXE；迁移完成后，后续启动仍按新摘要校验。
 */
export async function migratePreviousDeliveryManifest(context: MigrationContext): Promise<boolean> {
  const executable = context.executableFile?.trim()
  if (!context.packaged || !executable || !isAbsolute(executable)) return false
  const manifest = await readDeliveryManifest(context.layout)
  if (manifest.sha256 !== PREVIOUS_ARTIFACT_SHA256
    || manifest.sizeBytes !== PREVIOUS_ARTIFACT_SIZE
    || basename(executable) !== manifest.artifact) return false

  const information = await stat(executable)
  const currentSha256 = await fileDigest(executable)
  if (information.size === manifest.sizeBytes && currentSha256 === manifest.sha256) return false

  const manifestPath = join(context.layout.root, 'delivery-manifest.json')
  const source = await readFile(manifestPath, 'utf8')
  const updated = replaceSingle(
    replaceSingle(source, /("sha256"\s*:\s*")[0-9a-f]{64}("\s*,)/, `$1${currentSha256}$2`),
    /("size_bytes"\s*:\s*)\d+(\s*,)/,
    `$1${information.size}$2`,
  )
  const temporary = `${manifestPath}.updating-${process.pid}`
  await writeFile(temporary, updated, { encoding: 'utf8', flag: 'wx' })
  await rename(temporary, manifestPath)
  return true
}

function replaceSingle(source: string, pattern: RegExp, replacement: string): string {
  const matches = source.match(new RegExp(pattern.source, 'g'))
  if (matches?.length !== 1) throw new Error('U 盘交付清单迁移字段数量异常')
  return source.replace(pattern, replacement)
}
