import { randomUUID } from 'node:crypto'
import { mkdir, readFile, realpath, writeFile } from 'node:fs/promises'
import { basename, dirname, isAbsolute, relative, resolve, sep } from 'node:path'

export interface WorkspaceSelection {
  readonly token: string
  readonly path: string
  readonly name: string
}

export interface SessionWorkspace {
  readonly sessionId: string
  readonly path: string
  readonly name: string
}

function bindings(value: unknown): readonly SessionWorkspace[] {
  if (!Array.isArray(value)) return []
  const result: SessionWorkspace[] = []
  for (const item of value) {
    if (typeof item !== 'object' || item === null) continue
    const record = item as Readonly<Record<string, unknown>>
    if (typeof record.sessionId === 'string' && typeof record.path === 'string' && typeof record.name === 'string') {
      result.push({ sessionId: record.sessionId, path: record.path, name: record.name })
    }
  }
  return result
}

export class WorkspaceRegistry {
  private readonly pending = new Map<string, WorkspaceSelection>()
  private readonly sessions = new Map<string, SessionWorkspace>()
  private loaded = false

  constructor(private readonly storageFile: string) {}

  async select(): Promise<WorkspaceSelection | null> {
    const { dialog } = await import('electron')
    const result = await dialog.showOpenDialog({
      title: '选择本地工作区',
      buttonLabel: '使用此文件夹',
      properties: ['openDirectory', 'createDirectory'],
    })
    const path = result.filePaths[0]
    if (result.canceled || !path || !isAbsolute(path)) return null
    const selection = { token: randomUUID(), path: resolve(path), name: basename(path) }
    this.pending.set(selection.token, selection)
    return selection
  }

  async bind(sessionId: string, token: string | null): Promise<SessionWorkspace | null> {
    await this.load()
    if (!token) {
      this.sessions.delete(sessionId)
      await this.save()
      return null
    }
    const selection = this.pending.get(token)
    if (!selection) throw new Error('本地工作区选择已失效，请重新选择。')
    const binding = { sessionId, path: selection.path, name: selection.name }
    this.sessions.set(sessionId, binding)
    this.pending.delete(token)
    await this.save()
    return binding
  }

  async find(sessionId: string): Promise<SessionWorkspace | null> {
    await this.load()
    return this.sessions.get(sessionId) ?? null
  }

  async root(sessionId: string): Promise<string> {
    await this.load()
    const binding = this.sessions.get(sessionId)
    if (!binding) throw new Error('当前会话未选择本地工作区。')
    return realpath(binding.path)
  }

  async resolveInside(sessionId: string, relativePath: string): Promise<string> {
    await this.load()
    const binding = this.sessions.get(sessionId)
    if (!binding) throw new Error('当前会话未选择本地工作区。')
    if (isAbsolute(relativePath)) throw new Error('工作区文件路径必须是相对路径。')
    const workspaceRoot = await realpath(binding.path)
    const target = resolve(workspaceRoot, relativePath)
    const relation = relative(workspaceRoot, target)
    if (relation === '..' || relation.startsWith(`..${sep}`)) {
      throw new Error('请求路径超出当前会话工作区。')
    }
    const resolvedTarget = await realTarget(target)
    const resolvedRelation = relative(workspaceRoot, resolvedTarget)
    if (resolvedRelation === '..' || resolvedRelation.startsWith(`..${sep}`)) {
      throw new Error('请求路径通过链接指向工作区之外。')
    }
    return target
  }

  private async load(): Promise<void> {
    if (this.loaded) return
    this.loaded = true
    try {
      const content = JSON.parse(await readFile(this.storageFile, 'utf8')) as unknown
      for (const item of bindings(content)) this.sessions.set(item.sessionId, item)
    } catch (error) {
      const code = error instanceof Error && 'code' in error ? String(error.code) : ''
      if (code !== 'ENOENT') throw error
    }
  }

  private async save(): Promise<void> {
    await mkdir(dirname(this.storageFile), { recursive: true })
    await writeFile(this.storageFile, JSON.stringify([...this.sessions.values()], null, 2), 'utf8')
  }
}

async function realTarget(target: string): Promise<string> {
  try {
    return await realpath(target)
  } catch (error) {
    const code = error instanceof Error && 'code' in error ? String(error.code) : ''
    if (code !== 'ENOENT') throw error
    return resolve(await realpath(dirname(target)), basename(target))
  }
}
