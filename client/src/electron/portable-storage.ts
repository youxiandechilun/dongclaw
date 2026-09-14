import { lstat, mkdir, readdir, rm, statfs } from 'node:fs/promises'
import { join, resolve, sep } from 'node:path'
import type { PortableLayout } from './self-check/types'

export interface PortableStorageBreakdown {
  readonly totalBytes: string
  readonly freeBytes: string
  readonly sessionBytes: string
  readonly materialBytes: string
  readonly resultBytes: string
  readonly temporaryBytes: string
  readonly skillPackageBytes: string
}

export interface PortableTemporaryStorage {
  readonly temporaryBytes: string
  readonly resultDirectoryPath: string
}

export interface ClearPortableTemporaryResult {
  readonly freedBytes: string
  readonly clearedAt: string
}

async function directoryBytes(path: string): Promise<number> {
  let total = 0
  let entries
  try {
    entries = await readdir(path, { withFileTypes: true })
  } catch {
    return 0
  }
  for (const entry of entries) {
    const child = join(path, entry.name)
    if (entry.isSymbolicLink()) continue
    if (entry.isDirectory()) total += await directoryBytes(child)
    else if (entry.isFile()) total += (await lstat(child)).size
  }
  return total
}

export async function readPortableStorage(layout: PortableLayout): Promise<PortableStorageBreakdown> {
  const information = await statfs(layout.root)
  const [sessionBytes, materialBytes, resultBytes, temporaryBytes, skillPackageBytes] = await Promise.all([
    directoryBytes(join(layout.data, 'app-state')),
    directoryBytes(join(layout.data, 'materials')),
    directoryBytes(join(layout.data, 'results')),
    directoryBytes(join(layout.data, 'temp')),
    directoryBytes(join(layout.data, 'skills')),
  ])
  return {
    totalBytes: String(Number(information.blocks) * Number(information.bsize)),
    freeBytes: String(Number(information.bavail) * Number(information.bsize)),
    sessionBytes: String(sessionBytes),
    materialBytes: String(materialBytes),
    resultBytes: String(resultBytes),
    temporaryBytes: String(temporaryBytes),
    skillPackageBytes: String(skillPackageBytes),
  }
}

export async function readPortableTemporaryStorage(layout: PortableLayout): Promise<PortableTemporaryStorage> {
  return {
    temporaryBytes: String(await directoryBytes(join(layout.data, 'temp'))),
    resultDirectoryPath: join(layout.data, 'results'),
  }
}

export async function clearPortableTemporaryStorage(layout: PortableLayout): Promise<ClearPortableTemporaryResult> {
  const temporary = resolve(layout.data, 'temp')
  const dataRoot = `${resolve(layout.data)}${sep}`
  if (!`${temporary}${sep}`.toLowerCase().startsWith(dataRoot.toLowerCase())) {
    throw new Error('临时目录不在 dongclaw U 盘数据目录内')
  }
  const freedBytes = await directoryBytes(temporary)
  await rm(temporary, { recursive: true, force: true })
  await mkdir(temporary, { recursive: true })
  return { freedBytes: String(freedBytes), clearedAt: new Date().toISOString() }
}
