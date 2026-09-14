import { randomUUID } from 'node:crypto'
import { mkdir, readFile, readdir, rename, stat, writeFile } from 'node:fs/promises'
import { dirname, extname, join, relative, sep } from 'node:path'
import type { PortableLayout } from '../self-check/types'
import { assertRegularFileInside, INDEX_FILE, resultKind } from './paths'
import type { PortableResultFile, PortableResultKind } from './types'

interface ResultIndex {
  readonly version: 1
  readonly files: readonly PortableResultFile[]
}

function isResultFile(value: unknown): value is PortableResultFile {
  if (typeof value !== 'object' || value === null) return false
  const item = value as Readonly<Record<string, unknown>>
  return typeof item.fileId === 'string' && typeof item.fileName === 'string'
    && typeof item.localPath === 'string' && typeof item.createdAt === 'string'
    && typeof item.assistantId === 'string' && typeof item.sessionId === 'string'
}

export class PortableResultRegistry {
  private queue: Promise<void> = Promise.resolve()
  private reconciliation: Promise<void> | null = null

  constructor(private readonly layout: PortableLayout) {}

  root(): string {
    return join(this.layout.data, 'results')
  }

  async list(): Promise<readonly PortableResultFile[]> {
    await this.ensureReconciled()
    await this.queue
    const index = await this.read()
    const valid: PortableResultFile[] = []
    for (const item of index.files) {
      try {
        await assertRegularFileInside(this.root(), item.localPath)
        valid.push({ ...item, sizeBytes: String((await stat(item.localPath)).size) })
      } catch {
        // 索引中缺失或越界的记录不向渲染进程暴露。
      }
    }
    if (valid.length !== index.files.length) await this.replace(valid)
    return valid
  }

  async find(fileId: string): Promise<PortableResultFile> {
    const item = (await this.list()).find((candidate) => candidate.fileId === fileId)
    if (!item) throw new Error('本地成果不存在。')
    return item
  }

  async add(item: PortableResultFile): Promise<void> {
    await this.ensureReconciled()
    await this.mutate((files) => {
      if (files.some((candidate) => candidate.fileId === item.fileId)) throw new Error('成果编号重复。')
      return [item, ...files.filter((candidate) => pathKey(candidate.localPath) !== pathKey(item.localPath))]
    })
  }

  async remove(fileId: string): Promise<PortableResultFile> {
    await this.ensureReconciled()
    let removed: PortableResultFile | null = null
    await this.mutate((files) => files.filter((item) => {
      if (item.fileId !== fileId) return true
      removed = item
      return false
    }))
    if (!removed) throw new Error('本地成果不存在。')
    return removed
  }

  private async mutate(change: (files: readonly PortableResultFile[]) => readonly PortableResultFile[]): Promise<void> {
    const operation = this.queue.then(async () => {
      const current = await this.read()
      await this.write({ version: 1, files: change(current.files) })
    })
    this.queue = operation.catch(() => undefined)
    return operation
  }

  private async replace(files: readonly PortableResultFile[]): Promise<void> {
    await this.mutate(() => files)
  }

  private async ensureReconciled(): Promise<void> {
    if (this.reconciliation === null) {
      const operation = this.queue.then(() => this.reconcileWithDisk())
      this.queue = operation.catch(() => undefined)
      this.reconciliation = operation
    }
    await this.reconciliation
  }

  private async reconcileWithDisk(): Promise<void> {
    const index = await this.read()
    const files: PortableResultFile[] = []
    let changed = false
    for (const item of index.files) {
      const located = await this.locate(item.localPath)
      if (located === null) {
        changed = true
        continue
      }
      const sizeBytes = String((await stat(located)).size)
      files.push({ ...item, localPath: located, sizeBytes })
      if (located !== item.localPath || sizeBytes !== item.sizeBytes) changed = true
    }
    const knownPaths = new Set(files.map((item) => pathKey(item.localPath)))
    for (const localPath of await this.diskFiles(this.root())) {
      if (knownPaths.has(pathKey(localPath))) continue
      files.push(await this.recoveredFile(localPath))
      knownPaths.add(pathKey(localPath))
      changed = true
    }
    if (changed) await this.write({ version: 1, files })
  }

  private async locate(localPath: string): Promise<string | null> {
    try {
      await assertRegularFileInside(this.root(), localPath)
      return localPath
    } catch {
      const segments = pathSegments(localPath)
      let marker = -1
      for (let index = segments.length - 1; index >= 0; index -= 1) {
        if (segments[index]!.toLowerCase() !== 'results') continue
        marker = index
        break
      }
      if (marker < 0 || marker === segments.length - 1) return null
      const candidate = join(this.root(), ...segments.slice(marker + 1))
      try {
        await assertRegularFileInside(this.root(), candidate)
        return candidate
      } catch {
        return null
      }
    }
  }

  private async diskFiles(directory: string): Promise<readonly string[]> {
    const result: string[] = []
    for (const entry of await readdir(directory, { withFileTypes: true })) {
      if (entry.isSymbolicLink()) continue
      const path = join(directory, entry.name)
      if (entry.isDirectory()) result.push(...await this.diskFiles(path))
      else if (entry.isFile() && !isRegistryFile(entry.name)) result.push(path)
    }
    return result
  }

  private async recoveredFile(localPath: string): Promise<PortableResultFile> {
    const information = await stat(localPath)
    const segments = relative(this.root(), localPath).split(sep)
    const assistantName = segments.length >= 6 ? segments[3]! : '未知dong虾'
    const identity = randomUUID()
    return {
      fileId: identity, fileName: segments.at(-1)!, fileKind: recoveredKind(localPath),
      sizeBytes: String(information.size), thumbnailUrl: null,
      assistantId: `recovered:${assistantName}`, assistantKind: 'OFFICIAL',
      assistantName, assistantAvatarUrl: null,
      sessionId: `recovered:${identity}`, sessionTitle: '从U盘恢复的成果',
      taskId: `recovered:${identity}`, consumedPoints: null, localPath,
      durationSeconds: null, createdAt: information.mtime.toISOString(),
    }
  }

  private async read(): Promise<ResultIndex> {
    await mkdir(this.root(), { recursive: true })
    try {
      const value = JSON.parse(await readFile(join(this.root(), INDEX_FILE), 'utf8')) as unknown
      if (typeof value !== 'object' || value === null) return { version: 1, files: [] }
      const files = (value as Readonly<Record<string, unknown>>).files
      return { version: 1, files: Array.isArray(files) ? files.filter(isResultFile) : [] }
    } catch (error) {
      const code = error instanceof Error && 'code' in error ? String(error.code) : ''
      if (code === 'ENOENT' || error instanceof SyntaxError) return { version: 1, files: [] }
      throw error
    }
  }

  private async write(index: ResultIndex): Promise<void> {
    const target = join(this.root(), INDEX_FILE)
    const temporary = `${target}.writing`
    await mkdir(dirname(target), { recursive: true })
    await writeFile(temporary, `${JSON.stringify(index, null, 2)}\n`, 'utf8')
    await rename(temporary, target)
  }
}

function pathSegments(value: string): readonly string[] {
  return value.replace(/\\/g, '/').split('/').filter((segment) => segment.length > 0)
}

function pathKey(value: string): string {
  return value.replace(/\\/g, '/').toLocaleLowerCase('en-US')
}

function isRegistryFile(name: string): boolean {
  return name.startsWith(INDEX_FILE) || name.endsWith('.dongclaw-reservation') || name.startsWith('.result-index-probe-')
}

function recoveredKind(fileName: string): PortableResultKind {
  const extension = extname(fileName).toLowerCase()
  if (['.jpg', '.jpeg', '.png', '.webp', '.gif'].includes(extension)) return 'IMAGE'
  if (['.mp4', '.webm'].includes(extension)) return 'VIDEO'
  return resultKind(fileName)
}
