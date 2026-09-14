import { describe, expect, it, vi } from 'vitest'
import type { SessionMaterial } from '../../api/contract/file'
import { prepareSessionAttachments } from './session-attachments'

const SESSION_ID = '01J00000000000000000000000'
const MATERIAL_ID = '11111111-1111-4111-8111-111111111111'

describe('会话图片附件准备', () => {
  it('同时生成模型图片输入和消息缩略图', async () => {
    const desktop = {
      readSessionMaterial: vi.fn(async () => ({
        materialId: MATERIAL_ID,
        fileName: '参考图.png',
        fileKind: 'IMAGE' as const,
        mimeType: 'image/png',
        bytes: new Uint8Array([1, 2, 3]),
      })),
      portableMaterialContentUrl: vi.fn(
        () => `dongclaw-material://content/${SESSION_ID}/${MATERIAL_ID}`,
      ),
    }
    const material: SessionMaterial = {
      materialId: MATERIAL_ID,
      sessionId: SESSION_ID,
      fileName: '参考图.png',
      fileKind: 'IMAGE',
      sizeBytes: '3',
      thumbnailUrl: null,
      parseState: 'READY',
      progressPercent: null,
      failureReason: null,
      createdAt: '2026-08-18T13:30:00+08:00',
    }

    const prepared = await prepareSessionAttachments(
      desktop, SESSION_ID, [material], [MATERIAL_ID],
    )

    expect(prepared.mediaInputs).toEqual([expect.objectContaining({
      materialId: MATERIAL_ID,
      mimeType: 'image/png',
      dataBase64: 'AQID',
    })])
    expect(prepared.messageAttachments).toEqual([expect.objectContaining({
      attachmentId: MATERIAL_ID,
      thumbnailUrl: `dongclaw-material://content/${SESSION_ID}/${MATERIAL_ID}`,
    })])
  })
})
