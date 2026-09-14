import { mkdtemp, readFile, rm, stat, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import type { PortableLayout } from '../self-check/types'
import { listSessionMaterials } from '../session-materials'
import { PortableResultService } from './service'

const SESSION_ID = '01J00000000000000000000000'
const TASK_ID = '01J00000000000000000000001'
const ASSISTANT_ID = '01J00000000000000000000002'

describe('U 盘本地成果服务', () => {
  let root: string
  let layout: PortableLayout

  beforeEach(async () => {
    root = await mkdtemp(join(tmpdir(), 'dongclaw-results-'))
    layout = {
      root, data: join(root, 'dongclaw-data'),
      workspaces: join(root, 'dongclaw-data', 'workspaces'),
      resources: join(root, 'resources'), tools: join(process.cwd(), 'runtime', 'tools'),
    }
  })

  afterEach(async () => {
    await rm(root, { recursive: true, force: true })
  })

  it('按日期、dong虾名称和类型保存，并在重启服务后仍可查询', async () => {
    const service = new PortableResultService(layout)
    const created = await service.create(request('周报?.md', '# 周报\n\n真实成果'))

    expect(created.localPath).toContain(join('dong文文', '代码与文本'))
    expect(created.fileName).toBe('周报_.md')
    expect(await readFile(created.localPath, 'utf8')).toContain('真实成果')
    expect((await stat(created.localPath)).size).toBeGreaterThan(0)

    const restarted = new PortableResultService(layout)
    const page = await restarted.page({ pageNo: 1, pageSize: 20 })
    expect(page.total).toBe('1')
    expect(page.items[0]?.fileId).toBe(created.fileId)
    expect((await restarted.preview(created.fileId)).textContent).toContain('真实成果')
  })

  it('并发创建同名成果时自动编号且不覆盖任何内容', async () => {
    const service = new PortableResultService(layout)
    const [first, second] = await Promise.all([
      service.create(request('国内中转站现状.md', '# 第一份调研')),
      service.create(request('国内中转站现状.md', '# 第二份调研')),
    ])

    expect(new Set([first.fileName, second.fileName])).toEqual(new Set([
      '国内中转站现状.md', '国内中转站现状 (2).md',
    ]))
    const contents = await Promise.all([
      readFile(first.localPath, 'utf8'), readFile(second.localPath, 'utf8'),
    ])
    expect(new Set(contents)).toEqual(new Set(['# 第一份调研', '# 第二份调研']))
  })

  it('索引意外清空时从 U 盘真实文件自动恢复成果', async () => {
    const service = new PortableResultService(layout)
    const created = await service.create(request('应急报告.docx', '# 应急报告\n\n索引恢复验证'))
    await writeFile(
      join(layout.data, 'results', '.results-index.json'),
      '{\n  "version": 1,\n  "files": []\n}\n',
      'utf8',
    )

    const restarted = new PortableResultService(layout)
    const page = await restarted.page({ pageNo: 1, pageSize: 20 })

    expect(page.total).toBe('1')
    expect(page.items[0]?.fileName).toBe(created.fileName)
    expect(page.items[0]?.fileKind).toBe('WORD')
    expect(page.items[0]?.assistantName).toBe('dong文文')
    expect(page.items[0]?.sessionTitle).toBe('从U盘恢复的成果')
    expect((await restarted.preview(page.items[0]!.fileId)).officePreview?.kind).toBe('WORD')
  })

  it('可复制引用到目标会话，并从 U 盘真实删除成果', async () => {
    const service = new PortableResultService(layout)
    const created = await service.create(request('说明.txt', '可引用内容'))
    const material = await service.reference(created.fileId, SESSION_ID)

    expect(material.fileName).toBe('说明.txt')
    expect(await listSessionMaterials(layout, SESSION_ID)).toHaveLength(1)
    await service.remove(created.fileId)
    await expect(stat(created.localPath)).rejects.toMatchObject({ code: 'ENOENT' })
    expect((await service.page({ pageNo: 1, pageSize: 20 })).total).toBe('0')
  })

  it('使用便携 Python 真实生成 Word、PDF、Excel 和 PowerPoint', async () => {
    const service = new PortableResultService(layout)
    const sources = [
      ['验证.docx', '# 工作报告\n\n本次工作围绕流式生成能力验证开展。'],
      ['验证.pdf', '# 验证\n\nPDF 真实文件'],
      ['验证.xlsx', '{"sheets":[{"name":"数据","rows":[["名称","状态"],["Excel","通过"]]}]}'],
      ['验证.pptx', '{"slides":[{"title":"验证","bullets":["PowerPoint 真实文件"]}]}'],
    ] as const
    const created = []
    for (const [fileName, content] of sources) created.push(await service.create(request(fileName, content)))

    expect(created.map((item) => item.fileKind)).toEqual(['WORD', 'PDF', 'EXCEL', 'PPT'])
    for (const item of created) expect((await stat(item.localPath)).size).toBeGreaterThan(1_000)
    const pdf = await readFile(created[1]!.localPath)
    expect(pdf.subarray(0, 4).toString('ascii')).toBe('%PDF')
    const wordPreview = await service.preview(created[0]!.fileId)
    expect(wordPreview.officePreview?.kind).toBe('WORD')
    expect(JSON.stringify(wordPreview.officePreview)).toContain('工作报告')
    expect(JSON.stringify(wordPreview.officePreview)).toContain('本次工作围绕流式生成能力验证开展')
    expect((await service.preview(created[1]!.fileId)).officePreview).toBeNull()
    expect((await service.preview(created[2]!.fileId)).officePreview?.kind).toBe('EXCEL')
    expect((await service.preview(created[3]!.fileId)).officePreview?.kind).toBe('PPT')
  })

  it('创建并预览常见代码和结构化文本成果', async () => {
    const service = new PortableResultService(layout)
    const sources = [
      ['app.py', 'print("dongclaw")'],
      ['config.yaml', 'enabled: true'],
      ['index.html', '<main>dongclaw</main>'],
      ['main.ts', 'export const ready: boolean = true'],
    ] as const
    for (const [fileName, content] of sources) {
      const created = await service.create(request(fileName, content))
      expect(created.fileKind).toBe('CODE')
      expect(created.localPath).toContain(join('dong文文', '代码与文本'))
      expect((await service.preview(created.fileId)).textContent).toBe(content)
    }
  })

  it('把生成图片立即保存到 U 盘成果并支持预览', async () => {
    const service = new PortableResultService(layout)
    const png = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl4nGQAAAAASUVORK5CYII='
    const created = await service.importMedia({
      ...origin(), fileName: '生成图片.png', sourceUrl: `data:image/png;base64,${png}`,
      fileKind: 'IMAGE', durationSeconds: null,
    })

    expect(created.fileKind).toBe('IMAGE')
    expect(created.localPath).toContain(join('dong文文', '图片'))
    expect((await service.preview(created.fileId)).pageImageUrls[0]).toContain('data:image/png;base64,')
  })

  function request(fileName: string, content: string) {
    return {
      ...origin(), fileName, content,
    }
  }

  function origin() {
    return {
      taskId: TASK_ID, sessionId: SESSION_ID, sessionTitle: '第一条消息',
      assistantId: ASSISTANT_ID, assistantKind: 'OFFICIAL' as const,
      assistantName: 'dong文文', assistantAvatarUrl: null,
    }
  }
})
