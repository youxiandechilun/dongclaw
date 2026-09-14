import type { Identifier, IsoDateTime, PointAmount } from './common'

/**
 * 官方 dong虾配置清单。产品第 9.5 节：头像、名称、岗位定位、排序、启用状态
 * 全部由服务端下发，客户端只缓存与版本比对，不打包头像文件，不写死十只虾。
 */
export interface OfficialAssistant {
  readonly assistantId: Identifier
  readonly code: string
  readonly name: string
  /** 岗位定位，一行描述。 */
  readonly roleSummary: string
  readonly avatarUrl: string
  readonly avatarResourceVersion: string
  readonly sortOrder: number
  readonly enabled: boolean
}

export interface OfficialAssistantCatalog {
  /** 清单版本号，客户端按版本增量更新。 */
  readonly catalogVersion: string
  readonly assistants: readonly OfficialAssistant[]
  readonly updatedAt: IsoDateTime
}

export interface CustomAssistant {
  readonly assistantId: Identifier
  readonly name: string
  readonly roleSummary: string
  readonly avatarUrl: string | null
  readonly installedSkillCount: number
  readonly createdAt: IsoDateTime
  readonly updatedAt: IsoDateTime
}

/** 角色指令只对应提示词层级第二层，平台根规则不下发也不可编辑。 */
export interface AssistantRoleInstruction {
  readonly assistantId: Identifier
  readonly rolePositioning: string
  readonly capableTasks: readonly string[]
  readonly excludedTasks: readonly string[]
  readonly toneAndStyle: string
  readonly defaultDeliveryFormat: string
  readonly workflowPreference: string
  readonly questionsToAsk: readonly string[]
  readonly roleInstruction: string
  readonly examples: readonly RoleExample[]
  /** 乐观锁版本，避免向导覆盖用户手工修改。 */
  readonly version: string
  readonly updatedAt: IsoDateTime
  readonly lastUpdatedBy: 'USER_EDIT' | 'AI_WIZARD'
}

export interface RoleExample {
  readonly exampleId: Identifier
  readonly userMessage: string
  readonly assistantReply: string
}

export interface UpdateRoleInstructionRequest {
  readonly roleInstruction: string
  readonly defaultDeliveryFormat: string
  readonly examples: readonly { readonly userMessage: string; readonly assistantReply: string }[]
  readonly version: string
}

/** 创建向导会话，AI 一次只问一个主题。 */
export type WizardStep = 'SCENARIO' | 'ROLE' | 'NAME' | 'AVATAR' | 'SUMMARY' | 'COMPLETED'

export interface WizardTurn {
  readonly turnId: Identifier
  readonly role: 'WIZARD' | 'USER'
  readonly content: string
  readonly createdAt: IsoDateTime
  /** 可点选的示例回答，由服务端给出。 */
  readonly suggestedReplies: readonly string[]
}

export interface WizardConfirmedField {
  readonly key: string
  readonly label: string
  readonly value: string
}

export interface WizardSession {
  readonly wizardSessionId: Identifier
  readonly step: WizardStep
  readonly turns: readonly WizardTurn[]
  readonly confirmedFields: readonly WizardConfirmedField[]
  readonly draftName: string | null
  readonly draftRoleInstruction: string | null
  readonly estimatedPoints: PointAmount | null
}

export interface WizardReplyRequest {
  readonly wizardSessionId: Identifier
  readonly content: string
}

export interface AssistantNameCheckRequest {
  readonly name: string
}

export type NameRuleKey = 'DONG_PREFIX' | 'LENGTH' | 'NOT_OFFICIAL_DUPLICATE' | 'NOT_USER_DUPLICATE' | 'CONTENT_SAFE'

export interface AssistantNameCheckResult {
  readonly valid: boolean
  readonly rules: readonly {
    readonly key: NameRuleKey
    readonly label: string
    readonly passed: boolean
    readonly message: string | null
  }[]
}

export interface CreateCustomAssistantRequest {
  readonly wizardSessionId: Identifier
  readonly name: string
  readonly avatarResourceId: Identifier
}

export interface DeleteCustomAssistantRequest {
  readonly assistantId: Identifier
  /** 需用户输入助手名称确认。 */
  readonly confirmedName: string
}
