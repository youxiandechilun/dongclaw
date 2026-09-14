import { mkdtemp, mkdir, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import type { PortableLayout } from './self-check/types'
import {
  bindSessionMaterials,
  listMessageAttachments,
  listSessionMaterials,
  readSessionMaterial,
  removeSessionMaterial,
  storeSessionMaterial,
} from './session-materials'

const SESSION_ID = '01J00000000000000000000000'
const MESSAGE_ID = '01J00000000000000000000001'

describe('U 盘本地会话资料', () => {
  let root = ''
  let layout: PortableLayout

  beforeEach(async () => {
    root = await mkdtemp(join(tmpdir(), 'dongclaw-materials-'))
    const data = join(root, 'dongclaw-data')
    layout = {
      root,
      data,
      workspaces: join(data, 'workspaces'),
      resources: join(root, 'resources'),
      tools: join(root, 'tools'),
    }
    await mkdir(data, { recursive: true })
  })

  afterEach(async () => {
    await rm(root, { recursive: true, force: true })
  })

  it('保存、列出并删除当前会话资料', async () => {
    const created = await storeSessionMaterial(
      layout,
      SESSION_ID,
      '季度报告.docx',
      new Uint8Array([1, 2, 3, 4]),
    )
    expect(created.fileName).toBe('季度报告.docx')
    expect(created.fileKind).toBe('WORD')
    expect(created.sizeBytes).toBe('4')

    const listed = await listSessionMaterials(layout, SESSION_ID)
    expect(listed).toHaveLength(1)
    expect(listed[0]?.materialId).toBe(created.materialId)

    await removeSessionMaterial(layout, SESSION_ID, created.materialId)
    await expect(listSessionMaterials(layout, SESSION_ID)).resolves.toEqual([])
  })

  it('拒绝越界会话标识和空文件', async () => {
    await expect(listSessionMaterials(layout, '../outside')).rejects.toThrow('会话标识无效')
    await expect(storeSessionMaterial(
      layout,
      SESSION_ID,
      'empty.txt',
      new Uint8Array(),
    )).rejects.toThrow('资料文件为空')
  })

  it('只允许模型任务读取受限大小的图片资料', async () => {
    const created = await storeSessionMaterial(
      layout,
      SESSION_ID,
      '参考图.png',
      new Uint8Array([137, 80, 78, 71]),
    )
    await expect(readSessionMaterial(layout, SESSION_ID, created.materialId)).resolves.toMatchObject({
      fileName: '参考图.png',
      fileKind: 'IMAGE',
      mimeType: 'image/png',
    })
  })

  it('发送后从输入区移除资料，并按消息保留图片附件', async () => {
    const created = await storeSessionMaterial(
      layout,
      SESSION_ID,
      '参考图.png',
      new Uint8Array([137, 80, 78, 71]),
    )

    await bindSessionMaterials(layout, SESSION_ID, MESSAGE_ID, [created.materialId])

    await expect(listSessionMaterials(layout, SESSION_ID)).resolves.toEqual([])
    await expect(listMessageAttachments(layout, SESSION_ID)).resolves.toEqual([
      expect.objectContaining({
        messageId: MESSAGE_ID,
        attachmentId: created.materialId,
        fileName: '参考图.png',
        fileKind: 'IMAGE',
        fileType: 'image/png',
      }),
    ])
    await expect(readSessionMaterial(layout, SESSION_ID, created.materialId)).resolves.toMatchObject({
      fileName: '参考图.png',
    })
  })
})
