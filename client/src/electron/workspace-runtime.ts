import { execFile } from 'node:child_process'
import { lstat, mkdir, readFile, readdir, stat } from 'node:fs/promises'
import { dirname, join, resolve, sep } from 'node:path'
import { portableProcessEnvironment, portableTemporaryRoot } from './self-check/process-environment'
import type { PortableLayout } from './self-check/types'
import { resolveReadOnlyPath, type KnownWindowsDirectories } from './read-only-paths'

const MAX_TEXT_BYTES = 2 * 1024 * 1024
const MAX_OUTPUT_BYTES = 2 * 1024 * 1024

export interface WorkspaceSearchMatch {
  readonly path: string
  readonly line: number
  readonly column: number
  readonly text: string
}

export interface WorkspaceProcessResult {
  readonly exitCode: number
  readonly stdout: string
  readonly stderr: string
}

export interface ReadOnlyDirectoryEntry {
  readonly name: string
  readonly type: 'DIRECTORY' | 'FILE' | 'SYMBOLIC_LINK' | 'OTHER'
  readonly fullPath: string
  readonly sizeBytes: number | null
  readonly modifiedAt: string
}

export class WorkspaceRuntime {
  constructor(
    private readonly layout: PortableLayout,
    private readonly knownDirectories: () => KnownWindowsDirectories,
  ) {}

  async listDirectory(requestedPath: string): Promise<readonly ReadOnlyDirectoryEntry[]> {
    const target = this.target(requestedPath)
    const information = await stat(target)
    if (!information.isDirectory()) throw new Error('请求路径不是文件夹。')
    const names = await readdir(target)
    if (names.length > 500) throw new Error('文件夹项目超过 500 个，请指定更小的子目录。')
    const entries = await Promise.all(names.map(async (name): Promise<ReadOnlyDirectoryEntry> => {
      const fullPath = join(target, name)
      const item = await lstat(fullPath)
      const type = item.isSymbolicLink() ? 'SYMBOLIC_LINK'
        : item.isDirectory() ? 'DIRECTORY' : item.isFile() ? 'FILE' : 'OTHER'
      return {
        name,
        type,
        fullPath,
        sizeBytes: item.isFile() ? item.size : null,
        modifiedAt: item.mtime.toISOString(),
      }
    }))
    return entries.sort((left, right) => {
      if (left.type !== right.type) return left.type === 'DIRECTORY' ? -1 : 1
      return left.name.localeCompare(right.name, 'zh-CN')
    })
  }

  async readText(requestedPath: string): Promise<string> {
    const target = this.target(requestedPath)
    const information = await stat(target)
    if (!information.isFile()) throw new Error('请求路径不是文件。')
    if (information.size > MAX_TEXT_BYTES) throw new Error('文件超过 2 MB，不能直接读取。')
    return readFile(target, 'utf8')
  }

  async writeText(): Promise<void> {
    throw new Error('本地文件只允许查看，禁止编辑或覆盖。')
  }

  async search(requestedPath: string, pattern: string): Promise<readonly WorkspaceSearchMatch[]> {
    if (!pattern.trim() || pattern.length > 500) throw new Error('搜索内容长度必须在 1 到 500 个字符之间。')
    const target = this.target(requestedPath)
    const information = await stat(target)
    const root = information.isDirectory() ? target : dirname(target)
    const executable = join(this.layout.tools, 'rg', 'rg.exe')
    const result = await execute(this.layout, executable, [
      '--line-number', '--column', '--color', 'never', '--max-count', '200',
      '--', pattern, information.isDirectory() ? '.' : target,
    ], root, 30_000)
    if (result.exitCode !== 0 && result.exitCode !== 1) throw new Error(result.stderr || '工作区搜索失败。')
    return result.stdout.split(/\r?\n/).filter(Boolean).flatMap(parseSearchLine)
      .map((match) => ({ ...match, path: resolve(root, match.path) })).slice(0, 200)
  }

  async runPython(): Promise<WorkspaceProcessResult> {
    throw new Error('本地文件只允许查看，禁止执行脚本。')
  }

  private target(requestedPath: string): string {
    return resolveReadOnlyPath(requestedPath, this.knownDirectories())
  }
}

function parseSearchLine(line: string): readonly WorkspaceSearchMatch[] {
  const match = /^(.*?):(\d+):(\d+):(.*)$/.exec(line)
  if (!match?.[1] || !match[2] || !match[3]) return []
  return [{ path: match[1].replace(/^\.\\/, ''), line: Number(match[2]), column: Number(match[3]), text: match[4] ?? '' }]
}

async function execute(
  layout: PortableLayout,
  executable: string,
  arguments_: readonly string[],
  cwd: string,
  timeout: number,
): Promise<WorkspaceProcessResult> {
  const resolvedExecutable = resolve(executable)
  const toolRoot = resolve(layout.tools) + sep
  if (!resolvedExecutable.toLowerCase().startsWith(toolRoot.toLowerCase())) {
    throw new Error(`拒绝执行 U 盘工具目录之外的程序：${resolvedExecutable}`)
  }
  await mkdir(portableTemporaryRoot(layout), { recursive: true })
  return new Promise((resolveResult, reject) => {
    execFile(resolvedExecutable, [...arguments_], {
      cwd,
      env: portableProcessEnvironment(layout),
      encoding: 'utf8',
      windowsHide: true,
      timeout,
      maxBuffer: MAX_OUTPUT_BYTES,
    }, (error, stdout, stderr) => {
      const exitCode = error && 'code' in error && typeof error.code === 'number' ? error.code : error ? -1 : 0
      if (error && exitCode === -1) return reject(error)
      resolveResult({ exitCode, stdout: String(stdout), stderr: String(stderr) })
    })
  })
}
