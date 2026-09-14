import type { MessageAttachment } from '../../api/contract/session'
import type { SessionMaterial } from '../../api/contract/file'
import type { TaskMediaInput } from '../../api/contract/task'
import type { DongclawDesktopApi } from '../../electron/preload'
import { uint8ArrayToBase64 } from './binary'

type AttachmentDesktop = Pick<
  DongclawDesktopApi,
  'readSessionMaterial' | 'portableMaterialContentUrl'
>

export interface PreparedSessionAttachments {
  readonly mediaInputs: readonly TaskMediaInput[]
  readonly messageAttachments: readonly MessageAttachment[]
}

export async function prepareSessionAttachments(
  desktop: AttachmentDesktop | undefined,
  sessionId: string,
  materials: readonly SessionMaterial[],
  materialIds: readonly string[],
): Promise<PreparedSessionAttachments> {
  const selected = materialIds.map((materialId) => {
    const material = materials.find((item) => item.materialId === materialId)
    if (!material) throw new Error('已选择的图片资料不存在，请重新添加')
    return material
  })
  const mediaInputs: TaskMediaInput[] = []
  const messageAttachments: MessageAttachment[] = []
  for (const material of selected) {
    const content = await desktop?.readSessionMaterial(sessionId, material.materialId)
    if (!content) throw new Error('Windows 客户端无法读取已选择的图片资料')
    if (['image/png', 'image/jpeg', 'image/webp', 'image/gif'].includes(content.mimeType)
      || content.mimeType.startsWith('audio/')
      || content.mimeType.startsWith('video/')) {
      mediaInputs.push({
        materialId: content.materialId,
        fileName: content.fileName,
        mimeType: content.mimeType,
        sizeBytes: Number(material.sizeBytes),
        dataBase64: content.mimeType.startsWith('image/')
          ? uint8ArrayToBase64(content.bytes)
          : '',
      })
    }
    messageAttachments.push({
      attachmentId: material.materialId,
      fileName: material.fileName,
      fileType: content.mimeType,
      sizeBytes: material.sizeBytes,
      thumbnailUrl: material.fileKind === 'IMAGE'
        ? desktop?.portableMaterialContentUrl(sessionId, material.materialId) ?? null
        : null,
    })
  }
  return { mediaInputs, messageAttachments }
}
