import type { Identifier, IsoDateTime, PointAmount } from './common'

export type AssistantKind = 'OFFICIAL' | 'CUSTOM'

export interface ChatSessionSummary {
  readonly sessionId: Identifier
  readonly assistantId: Identifier
  readonly assistantKind: AssistantKind
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
  readonly title: string
  readonly lastActiveAt: IsoDateTime
  readonly pinned: boolean
  readonly unfinishedTaskCount: number
}

export interface AssistantSessionGroup {
  readonly assistantId: Identifier
  readonly assistantKind: AssistantKind
  readonly sessions: readonly ChatSessionSummary[]
}

export type MessageRole = 'USER' | 'ASSISTANT'

/** 消息来源渠道，手机渠道任务需要在气泡上标明来源。 */
export type MessageOrigin = 'CLIENT' | 'CHAT_CHANNEL'

export interface MessageAttachment {
  readonly attachmentId: Identifier
  readonly fileName: string
  readonly fileType: string
  readonly sizeBytes: string
  readonly thumbnailUrl: string | null
}

/** 结构化识别结果，用于图片理解任务展示。 */
export interface RecognitionField {
  readonly label: string
  readonly value: string
  readonly confident: boolean
}

export interface RecognitionResult {
  readonly sourceImageUrl: string
  readonly fields: readonly RecognitionField[]
  readonly uncertainCount: number
  readonly analysis: string
}

export interface ChatMessage {
  readonly messageId: Identifier
  readonly sessionId: Identifier
  readonly role: MessageRole
  readonly origin: MessageOrigin
  /** 手机渠道来源平台名称，由后端下发。 */
  readonly originChannelLabel: string | null
  readonly content: string
  readonly attachments: readonly MessageAttachment[]
  /** 该消息触发的任务，用于渲染任务清单与成果卡。 */
  readonly taskId: Identifier | null
  readonly recognition: RecognitionResult | null
  readonly createdAt: IsoDateTime
}

export interface MessagePageQuery {
  readonly sessionId: Identifier
  /** 游标分页，取更早的消息。 */
  readonly beforeMessageId?: Identifier
  readonly pageSize: number
}

export interface MessagePage {
  readonly items: readonly ChatMessage[]
  readonly hasMore: boolean
  readonly nextCursor: Identifier | null
}

export interface CreateSessionRequest {
  readonly assistantId: Identifier
}

export interface RenameSessionRequest {
  readonly sessionId: Identifier
  readonly title: string
}

export interface SendMessageRequest {
  readonly sessionId: Identifier
  readonly content: string
  /** 只有用户在本会话主动选择的资料才能进入上下文。 */
  readonly materialIds: readonly Identifier[]
}

export interface SendMessageResult {
  readonly message: ChatMessage
  /** 需要用户确认积分时返回待确认任务，不自动执行。 */
  readonly pendingTaskId: Identifier | null
  readonly estimatedPoints: PointAmount | null
}

export interface SessionSearchResult {
  readonly assistants: readonly {
    readonly assistantId: Identifier
    readonly assistantKind: AssistantKind
    readonly name: string
    readonly roleSummary: string
    readonly avatarUrl: string | null
  }[]
  readonly sessions: readonly ChatSessionSummary[]
}

export interface SuggestedPrompt {
  readonly promptId: Identifier
  readonly label: string
}

/** 新会话空态的建议任务由服务端按助手下发，客户端不写死文案。 */
export interface SessionOpening {
  readonly assistantId: Identifier
  readonly greeting: string
  readonly suggestedPrompts: readonly SuggestedPrompt[]
}

export interface SessionContextStatus {
  readonly usedUnits: number
  readonly limitUnits: number
  readonly remainingUnits: number
  readonly usagePercent: number
  readonly compactionAvailable: boolean
  readonly lastCompactedAt: IsoDateTime | null
}
