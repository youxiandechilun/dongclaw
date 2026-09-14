import { mkdir, mkdtemp, rm, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import type { PortableLayout } from './self-check/types'
import { WorkspaceRuntime } from './workspace-runtime'

const projectRoot = join(import.meta.dirname, '..', '..')
const tools = join(projectRoot, 'runtime', 'tools')

describe('全路径只读本地能力', () => {
  let temporaryRoot = ''
  let desktop = ''
  let downloads = ''
  let documents = ''
  let runtime: WorkspaceRuntime

  beforeEach(async () => {
    temporaryRoot = await mkdtemp(join(tmpdir(), 'dongclaw-read-only-test-'))
    desktop = join(temporaryRoot, 'Desktop')
    downloads = join(temporaryRoot, 'Downloads')
    documents = join(temporaryRoot, 'Documents')
    await Promise.all([mkdir(desktop), mkdir(downloads), mkdir(documents)])
    const layout: PortableLayout = {
      root: projectRoot,
      data: join(temporaryRoot, 'data'),
      workspaces: join(temporaryRoot, 'workspaces'),
      resources: join(projectRoot, 'runtime'),
      tools,
    }
    runtime = new WorkspaceRuntime(layout, () => ({ desktop, downloads, documents }))
  })

  afterEach(async () => {
    await rm(temporaryRoot, { recursive: true, force: true })
  })

  it('直接读取任意绝对路径且不需要选择工作区', async () => {
    const target = join(temporaryRoot, 'outside.txt')
    await writeFile(target, 'outside content', 'utf8')
    await expect(runtime.readText(target)).resolves.toBe('outside content')
  })

  it('解析桌面、下载和文档别名', async () => {
    await writeFile(join(desktop, '桌面文件.txt'), 'desktop', 'utf8')
    await writeFile(join(downloads, '下载文件.txt'), 'downloads', 'utf8')
    await writeFile(join(documents, '文档文件.txt'), 'documents', 'utf8')
    await expect(runtime.readText('我的桌面/桌面文件.txt')).resolves.toBe('desktop')
    await expect(runtime.readText('我的桌面 桌面文件.txt')).resolves.toBe('desktop')
    await expect(runtime.readText('下载/下载文件.txt')).resolves.toBe('downloads')
    await expect(runtime.readText('文档/文档文件.txt')).resolves.toBe('documents')
  })

  it('只读列出目录并返回完整路径和元数据', async () => {
    await mkdir(join(desktop, '子目录'))
    await writeFile(join(desktop, '清单.txt'), 'content', 'utf8')
    const entries = await runtime.listDirectory('桌面')
    expect(entries.map((entry) => entry.name)).toEqual(['子目录', '清单.txt'])
    expect(entries[1]).toMatchObject({
      type: 'FILE',
      fullPath: join(desktop, '清单.txt'),
      sizeBytes: 7,
    })
  })

  it('搜索指定绝对路径并限制为两百条', async () => {
    await writeFile(join(documents, 'inside.txt'), `${'needle\n'.repeat(240)}`, 'utf8')
    const matches = await runtime.search(documents, 'needle')
    expect(matches).toHaveLength(200)
    expect(matches.every((match) => match.path.startsWith(documents))).toBe(true)
  })

  it('明确拒绝编辑、覆盖和执行本机文件', async () => {
    await expect(runtime.writeText()).rejects.toThrow('只允许查看')
    await expect(runtime.runPython()).rejects.toThrow('禁止执行脚本')
  })

  it('拒绝设备路径和没有位置前缀的模糊路径', async () => {
    await expect(runtime.readText('\\\\.\\PhysicalDrive0')).rejects.toThrow('设备路径')
    await expect(runtime.readText('某个文件夹/资料.txt')).rejects.toThrow('绝对路径')
  })
})
