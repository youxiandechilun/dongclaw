/* file 域真实接口：会话资料与成果。 */

import type { PageResult } from '../contract/common'
import type {
  DeleteResultRequest,
  ReferenceResultRequest,
  ResultFile,
  ResultPreview,
  ResultQuery,
  SessionMaterial,
  UploadMaterialResult,
} from '../contract/file'
import { ClientApiError } from '../core/errors'

function desktopRequired() {
  const desktop = window.dongclawDesktop
  if (desktop) return desktop
  throw new ClientApiError({
    message: '当前不是 dongclaw Windows 客户端，无法读取 U 盘会话资料。',
    status: 0,
    code: 'CLIENT_DESKTOP_BRIDGE_UNAVAILABLE',
  })
}

/** 资料属于单个会话。切换会话时前端必须清空上一会话的资料引用。 */
export const getSessionMaterials = (sessionId: string): Promise<readonly SessionMaterial[]> =>
  desktopRequired().listSessionMaterials(sessionId)

export const uploadSessionMaterial = (
  sessionId: string,
  file: File,
  _idempotencyKey: string,
): Promise<UploadMaterialResult> => file.arrayBuffer().then(async (buffer) => ({
  material: await desktopRequired().storeSessionMaterial(
    sessionId,
    file.name,
    new Uint8Array(buffer),
  ),
}))

export const removeSessionMaterial = (sessionId: string, materialId: string): Promise<void> =>
  desktopRequired().removeSessionMaterial(sessionId, materialId)

/** 成果区直接读取授权 U 盘，不再访问已停用的云端占位接口。 */
export const getResults = (query: ResultQuery): Promise<PageResult<ResultFile>> =>
  desktopRequired().listPortableResults(query)

export const getResult = (fileId: string): Promise<ResultFile> =>
  desktopRequired().readPortableResult(fileId)

export const getResultPreview = (fileId: string): Promise<ResultPreview> =>
  desktopRequired().previewPortableResult(fileId)

/** 跨会话引用会打通会话隔离，必须由用户显式确认后调用。 */
export const referenceResultToSession = (body: ReferenceResultRequest): Promise<SessionMaterial> =>
  body.isolationBreachAcknowledged
    ? desktopRequired().referencePortableResult(body.fileId, body.targetSessionId)
    : Promise.reject(new ClientApiError({
      message: '引用成果前必须确认会话隔离提示。', status: 0, code: 'CLIENT_CONFIRMATION_REQUIRED',
    }))

export const deleteResult = (body: DeleteResultRequest): Promise<void> =>
  desktopRequired().removePortableResult(body.fileId)
