import type { Identifier, IsoDateTime, LongInteger } from './common'

/** 用户偏好由服务端保存，本地存储不充当业务数据库。 */
export type DefaultDeliveryFormat = 'ORIGINAL' | 'WORD' | 'EXCEL' | 'PPT' | 'PDF'

export interface UserPreferences {
  readonly language: string
  readonly autoDetectDeviceOnStartup: boolean
  readonly launchOnSystemStartup: boolean
  readonly notificationsEnabled: boolean
  readonly defaultDeliveryFormat: DefaultDeliveryFormat
  readonly interfaceScale: 'SMALL' | 'MEDIUM' | 'LARGE'
  /** 助手树是否手风琴式一次只展开一只。 */
  readonly assistantTreeAccordion: boolean
  readonly version: string
}

export type UpdatePreferencesRequest = Omit<UserPreferences, 'version'> & { readonly version: string }

export interface PrivacyOptions {
  readonly personalDataExportAvailable: boolean
  readonly accountCancellationAvailable: boolean
  readonly cancellationBlockedReason: string | null
  readonly documents: readonly {
    readonly key: string
    readonly label: string
    readonly url: string
  }[]
  readonly boundaryNotes: readonly { readonly title: string; readonly lines: readonly string[] }[]
}

export interface TemporaryStorageUsage {
  readonly temporaryBytes: LongInteger
  readonly resultDirectoryPath: string
}

export interface ClearTemporaryFilesResult {
  readonly freedBytes: LongInteger
  readonly clearedAt: IsoDateTime
}

/** 安全退出预检：写入中不允许直接退出。 */
export interface SafeExitPrecheck {
  readonly writing: boolean
  readonly pendingWriteCount: number
  readonly runningTaskCount: number
  readonly canExitSafely: boolean
  readonly blockingReason: string | null
}

export interface AccountSecurityOverview {
  readonly nickname: string
  readonly avatarUrl: string | null
  readonly maskedPhoneNumber: string | null
  readonly wechatBound: boolean
  readonly wechatMaskedNickname: string | null
  readonly cancellationRequestId: Identifier | null
}

export interface UpdateAccountAvatarRequest {
  readonly avatarResourceId: Identifier
}

export interface UpdateAccountPhoneRequest {
  readonly phoneNumber: string
  readonly verificationCode: string
}

export type NotificationCategory = 'TASK' | 'ACCOUNT' | 'ANNOUNCEMENT'

export interface NotificationItem {
  readonly notificationId: Identifier
  readonly category: NotificationCategory
  readonly title: string
  readonly body: string
  readonly read: boolean
  readonly createdAt: IsoDateTime
  /** 点击后跳转的会话或任务，由后端给出。 */
  readonly targetSessionId: Identifier | null
  readonly targetTaskId: Identifier | null
}

export interface LegalDocument {
  readonly documentKey: string
  readonly title: string
  readonly version: string
  readonly effectiveAt: IsoDateTime
  readonly bodyHtml: string
}

export interface AgreementVersionSummary {
  readonly documentKey: string
  readonly title: string
  readonly version: string
  readonly required: boolean
}

export interface AcceptAgreementRequest {
  readonly acceptances: readonly { readonly documentKey: string; readonly version: string }[]
}

/** 头像库由管理员统一维护，用户只能选择现有资源。 */
export interface AvatarResource {
  readonly resourceId: Identifier
  readonly url: string
  readonly label: string
}

export interface AvatarLibrary {
  readonly libraryVersion: string
  readonly resources: readonly AvatarResource[]
  readonly note: string | null
}

export interface AvatarCandidateRequest {
  readonly wizardSessionId: Identifier
  /** 用户对创作方向的补充说明。 */
  readonly creativeDirection: string | null
}

export interface AvatarCandidateSet {
  readonly generationId: Identifier
  readonly candidates: readonly AvatarResource[]
  readonly remainingFreeRegenerations: number
}
