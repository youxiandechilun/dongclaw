import type { Identifier, IsoDateTime, PointAmount, PollResult } from './common'

/** Skill 分类由服务端下发，客户端不写死分类列表。 */
export interface SkillCategory {
  readonly categoryId: Identifier
  readonly label: string
  readonly count: number
}

export interface SkillCategoryCatalog {
  readonly categories: readonly SkillCategory[]
  readonly installedCount: number
  readonly updatableCount: number
}

export type SkillInstallState = 'NOT_INSTALLED' | 'INSTALLED' | 'UPDATABLE'

export interface SkillSummary {
  readonly skillId: Identifier
  readonly name: string
  readonly summary: string
  readonly iconUrl: string | null
  readonly publisher: string
  readonly publisherVerified: boolean
  readonly version: string
  readonly tags: readonly string[]
  readonly installState: SkillInstallState
  readonly requiresPoints: boolean
  /** 是否与当前用户的自定义 dong虾兼容。 */
  readonly compatibleWithMyAssistants: boolean
}

export interface SkillPermission {
  readonly key: string
  readonly label: string
  readonly explanation: string
}

export interface SkillDetail extends SkillSummary {
  readonly description: string
  readonly scenarios: readonly string[]
  readonly examples: readonly { readonly title: string; readonly body: string }[]
  readonly permissions: readonly SkillPermission[]
  readonly requiredLocalTools: readonly string[]
  readonly accessesNetwork: boolean
  readonly supportedInputs: readonly string[]
  readonly supportedOutputs: readonly string[]
  readonly estimatedPointsRange: readonly [PointAmount, PointAmount] | null
  readonly dependencies: readonly string[]
  readonly conflicts: readonly string[]
  readonly changelog: readonly { readonly version: string; readonly note: string; readonly releasedAt: IsoDateTime }[]
  readonly signatureVerified: boolean
  readonly securityNote: string | null
  readonly packageSizeBytes: string
}

export interface SkillQuery {
  readonly pageNo: number
  readonly pageSize: number
  readonly keyword?: string
  readonly categoryId?: Identifier
  readonly pricing?: 'ALL' | 'FREE' | 'REQUIRES_POINTS'
  readonly compatibleOnly?: boolean
}

/** 安装目标只允许当前用户的自定义 dong虾，每次安装选择一只。 */
export type InstallCheckKey = 'PERMISSION' | 'DEPENDENCY' | 'CONFLICT'

export interface SkillInstallTarget {
  readonly assistantId: Identifier
  readonly assistantType: 'CUSTOM'
  readonly name: string
  readonly roleSummary: string
  readonly avatarUrl: string | null
  readonly installedSkillCount: number
  /** 当前这只自定义 dong虾针对当前 Skill 的独立安装状态。 */
  readonly installState: SkillInstallState
  readonly createdAt: IsoDateTime
  readonly updatedAt: IsoDateTime
}

export interface InstallCheckItem {
  readonly key: InstallCheckKey
  readonly label: string
  readonly passed: boolean
  readonly reason: string | null
  /** 冲突时指向已安装的冲突 Skill。 */
  readonly conflictingSkillId: Identifier | null
  readonly conflictingSkillName: string | null
  readonly overlappingCapability: string | null
}

export interface InstallTargetCheckRequest {
  readonly skillId: Identifier
  readonly assistantIds: readonly Identifier[]
}

export interface InstallTargetCheckResult {
  readonly installable: boolean
  readonly checks: readonly InstallCheckItem[]
}

export interface InstallSkillRequest {
  readonly skillId: Identifier
  readonly assistantIds: readonly Identifier[]
}

export type SkillInstallStepKey = 'DOWNLOAD' | 'VERIFY_SIGNATURE' | 'WRITE_DEVICE' | 'UPDATE_CAPABILITY'
export type SkillInstallationState = 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELLED'

export interface SkillInstallProgress {
  readonly installationId: Identifier
  readonly skillId: Identifier
  readonly skillName: string
  readonly targetAssistantName: string
  readonly packageSizeBytes: string
  readonly steps: readonly {
    readonly key: SkillInstallStepKey
    readonly label: string
    readonly state: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED'
    readonly progressPercent: number | null
  }[]
  readonly failureReason: string | null
}

export type SkillInstallPoll = PollResult<SkillInstallationState, SkillInstallProgress>

export interface InstalledSkill {
  readonly installationId: Identifier
  readonly skillId: Identifier
  readonly name: string
  readonly iconUrl: string | null
  readonly version: string
  readonly latestVersion: string | null
  readonly capabilitySummary: string
  readonly enabled: boolean
  readonly conflicted: boolean
  readonly conflictReason: string | null
  readonly installedAt: IsoDateTime
}

export interface InstalledSkillGroup {
  readonly assistantId: Identifier
  readonly assistantType: 'CUSTOM'
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
  readonly skills: readonly InstalledSkill[]
}

export interface ToggleSkillRequest {
  readonly installationId: Identifier
  readonly enabled: boolean
}

export interface UninstallSkillRequest {
  readonly installationId: Identifier
}

export interface UpdateSkillRequest {
  readonly installationId: Identifier
}
