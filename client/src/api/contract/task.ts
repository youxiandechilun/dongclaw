import type { Identifier, IsoDateTime, PointAmount, PollResult } from './common'

/** AI 任务状态，取自规范 10.3。 */
export type TaskStatus =
  | 'CREATED'
  | 'POINTS_RESERVED'
  | 'RUNNING'
  | 'WAITING_LOCAL'
  | 'WAITING_DOWNLOAD'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'CANCELLED'
  | 'SETTLED'

export type TaskStepState = 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'SKIPPED'

export interface TaskStep {
  readonly stepId: Identifier
  readonly label: string
  readonly state: TaskStepState
  /** 0-100，由后端给出，客户端不自行推算进度。 */
  readonly progressPercent: number | null
}

/**
 * 积分预估明细。按能力口径描述，界面任何位置不出现模型名称与 token 数。
 */
export interface PointsEstimateItem {
  readonly capabilityLabel: string
  readonly points: PointAmount
}

export interface PointsEstimate {
  readonly taskId: Identifier
  readonly taskName: string
  readonly items: readonly PointsEstimateItem[]
  readonly totalPoints: PointAmount
  readonly currentBalance: PointAmount
  readonly balanceSufficient: boolean
  /** 是否需要用户显式确认，由后端按高消耗规则判定。 */
  readonly confirmationRequired: boolean
}

export interface TaskResultFile {
  readonly fileId: Identifier
  readonly fileName: string
  readonly fileType: string
  readonly sizeBytes: string
  readonly thumbnailUrl: string | null
}

export interface TaskDetail {
  readonly taskId: Identifier
  readonly sessionId: Identifier
  readonly assistantId: Identifier
  readonly assistantName: string
  readonly taskName: string
  readonly status: TaskStatus
  readonly steps: readonly TaskStep[]
  readonly resultFiles: readonly TaskResultFile[]
  readonly reservedPoints: PointAmount | null
  readonly settledPoints: PointAmount | null
  /** 失败时的释放积分与原因，由后端给出。 */
  readonly releasedPoints: PointAmount | null
  readonly failureReason: string | null
  readonly retryable: boolean
  readonly originChannelLabel: string | null
  /** 提供商真实流式正文，仅在任务执行期间增量更新。 */
  readonly streamingText: string
  readonly streamRevision: number
  readonly createdAt: IsoDateTime
  readonly finishedAt: IsoDateTime | null
}

export interface RunningTaskSummary {
  readonly taskId: Identifier
  readonly sessionId: Identifier
  readonly assistantId: Identifier
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
  readonly taskName: string
  readonly status: TaskStatus
  readonly originChannelLabel: string | null
  readonly updatedAt: IsoDateTime
}

export interface CreateTaskRequest {
  readonly sessionId: Identifier
  readonly messageId: Identifier
  readonly localWorkspaceEnabled: boolean
  readonly mediaInputs: readonly TaskMediaInput[]
}

export interface TaskMediaInput {
  readonly materialId: Identifier
  readonly fileName: string
  readonly mimeType: string
  readonly sizeBytes: number
  readonly dataBase64: string
}

export type LocalTaskActionType = 'LIST_DIRECTORY' | 'READ_TEXT' | 'WRITE_TEXT' | 'SEARCH_TEXT' | 'RUN_PYTHON' | 'CREATE_ARTIFACT' | 'IMPORT_MEDIA' | 'PRODUCE_VIDEO'

export interface LocalTaskAction {
  readonly actionId: Identifier
  readonly type: LocalTaskActionType
  readonly path: string | null
  readonly pattern: string | null
  readonly content: string | null
  readonly arguments: readonly string[]
}

export interface LocalTaskActionBatch {
  readonly batchId: Identifier
  readonly taskId: Identifier
  readonly sessionId: Identifier
  readonly actions: readonly LocalTaskAction[]
}

export interface LocalTaskActionResult {
  readonly actionId: Identifier
  readonly succeeded: boolean
  readonly exitCode: number | null
  readonly stdout: string | null
  readonly stderr: string | null
  readonly errorMessage: string | null
}

export interface CompleteLocalTaskActionsRequest {
  readonly batchId: Identifier
  readonly results: readonly LocalTaskActionResult[]
}

export interface ConfirmTaskRequest {
  readonly taskId: Identifier
  /** 幂等键随请求头发送，这里记录用户确认的预估总额以便后端校验一致。 */
  readonly acknowledgedPoints: PointAmount
}

export interface CancelTaskRequest {
  readonly taskId: Identifier
  readonly reason: string
}

export type TaskStatusPoll = PollResult<TaskStatus, TaskDetail>

export type TaskStreamEventType = 'SNAPSHOT' | 'DELTA' | 'PROVIDER_FINISHED'

export interface TaskStreamEvent {
  readonly type: TaskStreamEventType
  readonly text: string
  readonly revision: number
}

/** Skill 首次使用授权请求，涉及代码执行、网络访问与高成本模型时出现。 */
export interface SkillPermissionPrompt {
  readonly promptId: Identifier
  readonly taskId: Identifier
  readonly skillId: Identifier
  readonly skillName: string
  readonly permissions: readonly {
    readonly key: string
    readonly label: string
    readonly explanation: string
  }[]
  readonly estimatedPoints: PointAmount | null
}

export interface ResolveSkillPermissionRequest {
  readonly promptId: Identifier
  readonly granted: boolean
  readonly rememberForSession: boolean
}
