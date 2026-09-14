import { ipcMain } from 'electron'
import type { PortableLayout } from '../self-check/types'
import {
  bindSessionMaterials,
  listMessageAttachments,
  listSessionMaterials,
  readSessionMaterial,
  removeSessionMaterial,
  storeSessionMaterial,
} from '../session-materials'

export function registerMaterialHandlers(layout: PortableLayout): void {
  ipcMain.handle('dongclaw:list-session-materials', (_event, sessionId: unknown) =>
    listSessionMaterials(layout, requiredText(sessionId, '会话')))
  ipcMain.handle('dongclaw:store-session-material', (
    _event, sessionId: unknown, fileName: unknown, bytes: unknown,
  ) => {
    if (!(bytes instanceof Uint8Array)) throw new Error('资料文件内容无效。')
    return storeSessionMaterial(
      layout, requiredText(sessionId, '会话'), requiredText(fileName, '资料文件名'), bytes,
    )
  })
  ipcMain.handle('dongclaw:remove-session-material', (_event, sessionId: unknown, materialId: unknown) =>
    removeSessionMaterial(layout, requiredText(sessionId, '会话'), requiredText(materialId, '资料')))
  ipcMain.handle('dongclaw:read-session-material', (_event, sessionId: unknown, materialId: unknown) =>
    readSessionMaterial(layout, requiredText(sessionId, '会话'), requiredText(materialId, '资料')))
  ipcMain.handle('dongclaw:list-message-attachments', (_event, sessionId: unknown) =>
    listMessageAttachments(layout, requiredText(sessionId, '会话')))
  ipcMain.handle('dongclaw:bind-session-materials', (
    _event, sessionId: unknown, messageId: unknown, materialIds: unknown,
  ) => {
    if (!Array.isArray(materialIds) || !materialIds.every((value) => typeof value === 'string')) {
      throw new Error('资料编号无效。')
    }
    return bindSessionMaterials(
      layout, requiredText(sessionId, '会话'), requiredText(messageId, '消息'), materialIds,
    )
  })
}

function requiredText(value: unknown, label: string): string {
  if (typeof value !== 'string' || !value.trim()) throw new Error(`${label}无效。`)
  return value
}
