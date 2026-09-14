/* task 域真实接口：任务生命周期、积分预留与本地工作区动作。 */

import type {
  CancelTaskRequest,
  ConfirmTaskRequest,
  CompleteLocalTaskActionsRequest,
  CreateTaskRequest,
  LocalTaskActionBatch,
  PointsEstimate,
  ResolveSkillPermissionRequest,
  RunningTaskSummary,
  SkillPermissionPrompt,
  TaskDetail,
  TaskStreamEvent,
  TaskStatusPoll,
} from '../contract/task'
import { taskEndpoints } from '../endpoints'
import { request } from '../core/http'
import type { ServerEventSubscription } from '../core/server-events'
import { subscribeServerEvents } from '../core/server-events'

export const createTask = (body: CreateTaskRequest, idempotencyKey: string): Promise<TaskDetail> =>
  request<TaskDetail, CreateTaskRequest>(taskEndpoints.create, { method: 'POST', body, idempotencyKey })

/** 预估积分按能力口径返回，界面不出现模型名称与 token 数。 */
export const estimateTaskPoints = (taskId: string): Promise<PointsEstimate> =>
  request<PointsEstimate>(taskEndpoints.estimate(taskId))

/** 用户确认后才执行，幂等键防止网络重试导致重复扣费。 */
export const confirmTask = (body: ConfirmTaskRequest, idempotencyKey: string): Promise<TaskDetail> =>
  request<TaskDetail, ConfirmTaskRequest>(taskEndpoints.confirm(body.taskId), {
    method: 'POST',
    body,
    idempotencyKey,
  })

/** 状态查询负责终态、积分和本地动作；正文增量由事件流直接传输。 */
export const getTaskStatus = (taskId: string, signal?: AbortSignal): Promise<TaskStatusPoll> =>
  request<TaskStatusPoll>(taskEndpoints.status(taskId), { signal })

function isTaskStreamEvent(value: unknown): value is TaskStreamEvent {
  if (typeof value !== 'object' || value === null) return false
  const candidate = value as Partial<TaskStreamEvent>
  return ['SNAPSHOT', 'DELTA', 'PROVIDER_FINISHED'].includes(candidate.type ?? '')
    && typeof candidate.text === 'string'
    && typeof candidate.revision === 'number'
}

export function subscribeTaskEvents(
  taskId: string,
  handlers: {
    readonly onEvent: (event: TaskStreamEvent) => void
    readonly onError: (message: string) => void
    readonly onClosed?: () => void
  },
): ServerEventSubscription {
  return subscribeServerEvents(taskEndpoints.events(taskId), {
    onEvent: (raw) => {
      try {
        const parsed: unknown = JSON.parse(raw.data)
        if (!isTaskStreamEvent(parsed)) {
          handlers.onError('实时返回的数据格式不正确，已改用状态同步。')
          return
        }
        handlers.onEvent(parsed)
      } catch {
        handlers.onError('实时返回的数据无法解析，已改用状态同步。')
      }
    },
    onError: (error) => handlers.onError(error.message),
    onClosed: handlers.onClosed,
  })
}

export const getTask = (taskId: string): Promise<TaskDetail> => request<TaskDetail>(taskEndpoints.detail(taskId))

export const cancelTask = (body: CancelTaskRequest): Promise<TaskDetail> =>
  request<TaskDetail, CancelTaskRequest>(taskEndpoints.cancel(body.taskId), { method: 'POST', body })

export const retryTask = (taskId: string, idempotencyKey: string): Promise<TaskDetail> =>
  request<TaskDetail>(taskEndpoints.retry(taskId), { method: 'POST', idempotencyKey })

/** 进行中分组数据源。没有未完成任务时后端返回空数组，分组不出现。 */
export const getRunningTasks = (): Promise<readonly RunningTaskSummary[]> =>
  request<readonly RunningTaskSummary[]>(taskEndpoints.running)

export const getLocalTaskActions = (taskId: string): Promise<LocalTaskActionBatch> =>
  request<LocalTaskActionBatch>(taskEndpoints.localActions(taskId))

export const completeLocalTaskActions = (
  taskId: string,
  body: CompleteLocalTaskActionsRequest,
): Promise<TaskDetail> =>
  request<TaskDetail, CompleteLocalTaskActionsRequest>(taskEndpoints.completeLocalActions(taskId), {
    method: 'POST',
    body,
  })

export const getSkillPermissionPrompt = (promptId: string): Promise<SkillPermissionPrompt> =>
  request<SkillPermissionPrompt>(taskEndpoints.permissionPrompt(promptId))

/** 授权后任务会继续执行并消耗积分，因此带幂等键防止重试导致重复执行。 */
export const resolveSkillPermission = (
  body: ResolveSkillPermissionRequest,
  idempotencyKey: string,
): Promise<TaskDetail> =>
  request<TaskDetail, ResolveSkillPermissionRequest>(taskEndpoints.resolvePermission(body.promptId), {
    method: 'POST',
    body,
    idempotencyKey,
  })
