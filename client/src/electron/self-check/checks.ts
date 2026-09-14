import type { App } from 'electron'
import { access, mkdir, rm, stat, statfs, writeFile } from 'node:fs/promises'
import { constants } from 'node:fs'
import { join, resolve, sep } from 'node:path'
import { fileDigest, readDeliveryManifest, readToolManifest, toolTreeDigest } from './delivery'
import type { LocalCheckResult, LocalCheckState, PortableLayout } from './types'
import { readPortableAuthorization } from './authorization'
import { registeredToolChecks } from './tool-probes'

const FREE_SPACE_FAIL_BYTES = 1024 ** 3
const FREE_SPACE_WARN_BYTES = 5 * 1024 ** 3

function failureText(error: unknown): string {
  return error instanceof Error ? `${error.name}: ${error.message}` : String(error)
}

async function deviceAuthorization(app: App, layout: PortableLayout): Promise<LocalCheckResult> {
  const authorization = await readPortableAuthorization(app, layout)
  if (!app.isPackaged) {
    return { key: 'DEVICE_AUTHORIZATION', state: 'SKIPPED', technicalDetail: authorization.failureReason }
  }
  return authorization.authorized
    ? {
        key: 'DEVICE_AUTHORIZATION',
        state: 'PASSED',
        technicalDetail: `授权编号 ${authorization.licenseId}，签发时间 ${authorization.issuedAt}`,
      }
    : { key: 'DEVICE_AUTHORIZATION', state: 'FAILED', technicalDetail: authorization.failureReason }
}

async function writable(layout: PortableLayout): Promise<LocalCheckResult> {
  const probe = join(layout.workspaces, `.write-probe-${process.pid}`)
  try {
    await mkdir(layout.workspaces, { recursive: true })
    await writeFile(probe, 'dongclaw', { flag: 'w' })
    await rm(probe, { force: true })
    return { key: 'WORKSPACE_WRITABLE', state: 'PASSED', technicalDetail: `可写目录 ${layout.workspaces}` }
  } catch (error) {
    return { key: 'WORKSPACE_WRITABLE', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

async function resultStorage(layout: PortableLayout): Promise<LocalCheckResult> {
  const directory = join(layout.data, 'results')
  const probe = join(directory, `.result-index-probe-${process.pid}.json`)
  try {
    await mkdir(directory, { recursive: true })
    const content = JSON.stringify({ checkedAt: new Date().toISOString(), portableRoot: layout.root })
    await writeFile(probe, content, { encoding: 'utf8', flag: 'wx' })
    if ((await stat(probe)).size !== Buffer.byteLength(content, 'utf8')) {
      throw new Error('成果索引读写字节数不一致')
    }
    await rm(probe)
    return { key: 'RESULT_STORAGE', state: 'PASSED', technicalDetail: `成果目录与本地索引可写：${directory}` }
  } catch (error) {
    await rm(probe, { force: true }).catch(() => undefined)
    return { key: 'RESULT_STORAGE', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

async function freeSpace(layout: PortableLayout): Promise<LocalCheckResult> {
  try {
    await mkdir(layout.data, { recursive: true })
    const stats = await statfs(layout.data)
    const available = Number(stats.bavail) * Number(stats.bsize)
    const state: LocalCheckState = available < FREE_SPACE_FAIL_BYTES ? 'FAILED' : available < FREE_SPACE_WARN_BYTES ? 'WARNING' : 'PASSED'
    return { key: 'FREE_SPACE', state, technicalDetail: `${layout.root} 可用 ${(available / 1024 ** 3).toFixed(2)} GB` }
  } catch (error) {
    return { key: 'FREE_SPACE', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

async function components(app: App, layout: PortableLayout): Promise<LocalCheckResult> {
  if (!app.isPackaged) return { key: 'CLIENT_COMPONENTS', state: 'SKIPPED', technicalDetail: '开发模式不校验打包产物' }
  try {
    const manifest = await readDeliveryManifest(layout)
    const required = [
      join(layout.root, manifest.artifact),
      join(layout.root, manifest.licenseFile),
      join(layout.root, 'delivery-manifest.json'),
      join(layout.root, 'tools-manifest.json'),
    ]
    const missing: string[] = []
    for (const path of required) {
      try { await access(path, constants.R_OK) } catch { missing.push(path) }
    }
    return missing.length === 0
      ? { key: 'CLIENT_COMPONENTS', state: 'PASSED', technicalDetail: `U 盘客户端 ${join(layout.root, manifest.artifact)}` }
      : { key: 'CLIENT_COMPONENTS', state: 'FAILED', technicalDetail: `U 盘缺少组件：${missing.join('、')}` }
  } catch (error) {
    return { key: 'CLIENT_COMPONENTS', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

function isMutableRuntimeCache(path: string): boolean {
  const normalized = path.replace(/\\/g, '/')
  return normalized.endsWith('.pyc')
    || normalized.endsWith('.pyo')
    || normalized.split('/').includes('__pycache__')
}

async function integrity(app: App, layout: PortableLayout): Promise<LocalCheckResult> {
  if (!app.isPackaged) return { key: 'FILE_INTEGRITY', state: 'SKIPPED', technicalDetail: '开发模式不校验发布清单' }
  try {
    const manifest = await readDeliveryManifest(layout)
    const artifact = join(layout.root, manifest.artifact)
    const information = await stat(artifact)
    if (information.size !== manifest.sizeBytes || await fileDigest(artifact) !== manifest.sha256) {
      throw new Error(`U 盘客户端文件摘要不一致：${manifest.artifact}`)
    }
    if (await fileDigest(join(layout.root, manifest.licenseFile)) !== manifest.licenseSha256) {
      throw new Error('U 盘授权文件摘要不一致：license.key')
    }
    if (await fileDigest(join(layout.root, '工具说明.md')) !== manifest.toolGuideSha256) {
      throw new Error('U 盘工具说明摘要不一致：工具说明.md')
    }
    return { key: 'FILE_INTEGRITY', state: 'PASSED', technicalDetail: `已核验 U 盘客户端、license.key 与交付文件：${layout.root}` }
  } catch (error) {
    return { key: 'FILE_INTEGRITY', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

async function toolIntegrity(app: App, layout: PortableLayout): Promise<LocalCheckResult> {
  if (!app.isPackaged) return { key: 'TOOL_INTEGRITY', state: 'SKIPPED', technicalDetail: '开发模式不校验 U 盘工具清单' }
  try {
    const delivery = await readDeliveryManifest(layout)
    const manifest = await readToolManifest(layout)
    const entries = manifest.files.filter((entry) => !isMutableRuntimeCache(entry.path))
    if (entries.length !== delivery.toolFileCount
      || manifest.treeSha256 !== delivery.toolTreeSha256
      || toolTreeDigest(entries) !== delivery.toolTreeSha256) {
      throw new Error('U 盘工具清单与交付清单不一致')
    }
    const toolRoot = resolve(layout.tools) + sep
    for (const entry of entries) {
      const path = resolve(layout.tools, entry.path)
      if (!path.toLowerCase().startsWith(toolRoot.toLowerCase())) throw new Error(`工具清单路径越界：${entry.path}`)
      const information = await stat(path)
      if (information.size !== entry.sizeBytes || await fileDigest(path) !== entry.sha256) {
        throw new Error(`工具文件摘要不一致：${entry.path}`)
      }
    }
    return { key: 'TOOL_INTEGRITY', state: 'PASSED', technicalDetail: `已核验 ${entries.length} 个 U 盘工具文件` }
  } catch (error) {
    return { key: 'TOOL_INTEGRITY', state: 'FAILED', technicalDetail: failureText(error) }
  }
}

export async function runLocalSelfCheck(app: App, layout: PortableLayout): Promise<readonly LocalCheckResult[]> {
  // 授权文件必须先完成校验，其余本地检查才允许开始。
  const authorization = await deviceAuthorization(app, layout)
  const portable: LocalCheckResult = app.isPackaged
    ? { key: 'PORTABLE_ROOT', state: 'PASSED', technicalDetail: `便携根目录 ${layout.root}` }
    : { key: 'PORTABLE_ROOT', state: 'SKIPPED', technicalDetail: `开发模式便携目录 ${layout.root}` }
  const toolChecks = await registeredToolChecks(layout)
  const remaining = await Promise.all([
    Promise.resolve(portable), writable(layout), resultStorage(layout), freeSpace(layout),
    components(app, layout), integrity(app, layout), toolIntegrity(app, layout),
  ])
  const byKey = new Map(toolChecks.map((check) => [check.key, check]))
  return [
    authorization, ...remaining.slice(0, 6),
    byKey.get('PYTHON_RUNTIME')!, byKey.get('RIPGREP')!,
    byKey.get('OFFICE_PYTHON_PACKAGES')!, byKey.get('MEDIA_TOOLS')!,
    remaining[6],
  ]
}
