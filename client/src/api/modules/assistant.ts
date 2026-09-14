/* assistant 域真实接口：官方清单与自定义助手。 */

import type {
  AssistantNameCheckRequest,
  AssistantNameCheckResult,
  AssistantRoleInstruction,
  CreateCustomAssistantRequest,
  CustomAssistant,
  DeleteCustomAssistantRequest,
  OfficialAssistantCatalog,
  UpdateRoleInstructionRequest,
  WizardReplyRequest,
  WizardSession,
} from '../contract/assistant'
import { assistantEndpoints } from '../endpoints'
import { request } from '../core/http'

/**
 * 官方 dong虾配置清单。客户端按 catalogVersion 增量更新并缓存到 U 盘，
 * 不打包头像文件，也不内置十只虾的名称与文案。
 */
export const getOfficialCatalog = (cachedCatalogVersion?: string): Promise<OfficialAssistantCatalog> =>
  request<OfficialAssistantCatalog>(assistantEndpoints.officialCatalog, {
    query: { knownVersion: cachedCatalogVersion },
  })

export const getCustomAssistants = (): Promise<readonly CustomAssistant[]> =>
  request<readonly CustomAssistant[]>(assistantEndpoints.customList)

export const getCustomAssistant = (assistantId: string): Promise<CustomAssistant> =>
  request<CustomAssistant>(assistantEndpoints.customDetail(assistantId))

export const createCustomAssistant = (
  body: CreateCustomAssistantRequest,
  idempotencyKey: string,
): Promise<CustomAssistant> =>
  request<CustomAssistant, CreateCustomAssistantRequest>(assistantEndpoints.createCustom, {
    method: 'POST',
    body,
    idempotencyKey,
  })

export const deleteCustomAssistant = (body: DeleteCustomAssistantRequest): Promise<void> =>
  request<void, DeleteCustomAssistantRequest>(assistantEndpoints.deleteCustom(body.assistantId), {
    method: 'DELETE',
    body,
  })

/** 只读写提示词层级第二层；平台安全与运行规则不下发、不可编辑。 */
export const getRoleInstruction = (assistantId: string): Promise<AssistantRoleInstruction> =>
  request<AssistantRoleInstruction>(assistantEndpoints.roleInstruction(assistantId))

export const updateRoleInstruction = (
  assistantId: string,
  body: UpdateRoleInstructionRequest,
): Promise<AssistantRoleInstruction> =>
  request<AssistantRoleInstruction, UpdateRoleInstructionRequest>(
    assistantEndpoints.updateRoleInstruction(assistantId),
    { method: 'PATCH', body },
  )

export const startWizardSession = (): Promise<WizardSession> =>
  request<WizardSession>(assistantEndpoints.wizardSessions, { method: 'POST' })

export const getWizardSession = (wizardSessionId: string): Promise<WizardSession> =>
  request<WizardSession>(assistantEndpoints.wizardSession(wizardSessionId))

export const replyToWizard = (body: WizardReplyRequest): Promise<WizardSession> =>
  request<WizardSession, WizardReplyRequest>(assistantEndpoints.wizardReply(body.wizardSessionId), {
    method: 'POST',
    body,
  })

export const checkAssistantName = (body: AssistantNameCheckRequest): Promise<AssistantNameCheckResult> =>
  request<AssistantNameCheckResult, AssistantNameCheckRequest>(assistantEndpoints.nameCheck, {
    method: 'POST',
    body,
  })
