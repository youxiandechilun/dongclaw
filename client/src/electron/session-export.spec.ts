import { mkdtemp, readFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import type { PortableLayout } from './self-check/types'
import { exportSessionMarkdown } from './session-export'

const SESSION_ID = '01J00000000000000000000000'

describe('U 盘本地会话导出', () => {
  let root = ''
  let layout: PortableLayout

  beforeEach(async () => {
    root = await mkdtemp(join(tmpdir(), 'dongclaw-export-'))
    const data = join(root, 'dongclaw-data')
    layout = {
      root,
      data,
      workspaces: join(data, 'workspaces'),
      resources: join(root, 'resources'),
      tools: join(root, 'tools'),
    }
  })

  afterEach(async () => {
    await rm(root, { recursive: true, force: true })
  })

  it('把 Markdown 写入便携数据导出目录并清理非法文件名字符', async () => {
    const target = await exportSessionMarkdown(
      layout, SESSION_ID, '合同/审阅', '# 对话\n\n正文\n',
    )
    expect(target).toContain(join('dongclaw-data', 'exports'))
    expect(target).toContain('合同_审阅')
    await expect(readFile(target, 'utf8')).resolves.toBe('# 对话\n\n正文\n')
  })

  it('拒绝越界会话标识和空导出内容', async () => {
    await expect(exportSessionMarkdown(
      layout, '../outside', '测试', '# 内容',
    )).rejects.toThrow('会话标识无效')
    await expect(exportSessionMarkdown(
      layout, SESSION_ID, '测试', '  ',
    )).rejects.toThrow('导出内容为空')
  })
})
