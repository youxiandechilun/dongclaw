import { onScopeDispose, type ComputedRef, type Ref } from 'vue'
import type { ChatSessionSummary } from '../../../api/contract/session'
import type { LocalTaskActionResult, TaskDetail, TaskStreamEvent } from '../../../api/contract/task'
import { ClientApiError, apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { recordClientEvent } from '../../../api/core/client-log'
import {
  cancelTask,
  completeLocalTaskActions,
  getLocalTaskActions,
  getTask,
  getTaskStatus,
  retryTask,
  subscribeTaskEvents,
} from '../../../api/modules/task'
import { useAssistantStore } from '../../../stores/assistant-store'
import { usePointsStore } from '../../../stores/points-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import { executeLocalTaskBatch } from '../../utils/local-task-actions'
import { newIdempotencyKey } from '../../utils/idempotency'

const ACTIVE_STATUSES = new Set([
  'CREATED',
  'POINTS_RESERVED',
  'RUNNING',
  'WAITING_LOCAL',
  'WAITING_DOWNLOAD',
])

export function useSessionTaskRuntime(
  session: ComputedRef<ChatSessionSummary | null>,
  actionError: Ref<string | null>,
) {
  const assistants = useAssistantStore()
  const points = usePointsStore()
  const workspace = useWorkspaceStore()
  let subscription: LiveSubscription | null = null
  let streamSubscription: LiveSubscription | null = null
  const executingLocalTaskIds = new Set<string>()
  const blockedLocalTaskIds = new Set<string>()
  const cachedLocalResults = new Map<string, {
    readonly batchId: string
    readonly results: readonly LocalTaskActionResult[]
  }>()
  let observedTaskId: string | null = null
  let restoreSequence = 0
  let streamSequence = 0

  function stopSubscriptions(): void {
    streamSequence += 1
    subscription?.stop()
    streamSubscription?.stop()
    subscription = null
    streamSubscription = null
    observedTaskId = null
  }

  function stop(): void {
    restoreSequence += 1
    stopSubscriptions()
  }

  function mergePolledTask(next: TaskDetail): TaskDetail {
    const current = workspace.activeTask
    if (current?.taskId !== next.taskId || current.streamRevision <= next.streamRevision) return next
    return {
      ...next,
      streamingText: current.streamingText,
      streamRevision: current.streamRevision,
    }
  }

  function applyStreamEvent(taskId: string, event: TaskStreamEvent): void {
    if (event.type === 'PROVIDER_FINISHED') return
    const current = workspace.activeTask
    if (current?.taskId !== taskId || event.revision < current.streamRevision) return
    if (event.type === 'SNAPSHOT') {
      workspace.setActiveTask({
        ...current, streamingText: event.text, streamRevision: event.revision,
      })
      return
    }
    if (event.revision !== current.streamRevision + 1) return
    workspace.setActiveTask({
      ...current,
      streamingText: current.streamingText + event.text,
      streamRevision: event.revision,
    })
  }

  function startStream(taskId: string): void {
    const sequence = ++streamSequence
    streamSubscription?.stop()
    streamSubscription = subscribeTaskEvents(taskId, {
      onEvent: (event) => applyStreamEvent(taskId, event),
      onError: (message) => {
        if (sequence === streamSequence) streamSubscription = null
        recordClientEvent({
          level: 'WARN', event: 'task_event_stream_fallback', taskId,
          code: message.includes('格式') ? 'CLIENT_EVENT_FORMAT_INVALID' : 'CLIENT_EVENT_STREAM_FALLBACK',
        })
      },
      onClosed: () => {
        if (sequence === streamSequence) streamSubscription = null
      },
    })
  }

  function observeCurrent(taskId: string): void {
    if (observedTaskId === taskId && subscription !== null) {
      if (streamSubscription === null) startStream(taskId)
      return
    }
    stopSubscriptions()
    observedTaskId = taskId
    startStream(taskId)
    subscription = subscribeLive({
      pollOnce: (signal) => getTaskStatus(taskId, signal),
      /* 服务端只有 SETTLED/CANCELLED 完成了消息落库和积分处理，不能在中间态提前停。 */
      isTerminal: (status) => ['CANCELLED', 'SETTLED'].includes(status),
      onUpdate: (result) => {
        if (!result.payload) return
        recordClientEvent({
          level: 'INFO', event: 'task_status_updated',
          taskId: result.payload.taskId, sessionId: result.payload.sessionId,
          taskStatus: result.payload.status,
          streamRevision: result.payload.streamRevision,
        })
        const merged = mergePolledTask(result.payload)
        workspace.setActiveTask(merged)
        void executePendingLocalActions(merged)
      },
      onComplete: (result) => {
        streamSubscription?.stop()
        streamSubscription = null
        observedTaskId = null
        recordClientEvent({
          level: 'INFO', event: 'task_observation_completed', taskId,
          taskStatus: result.state,
          streamRevision: result.payload?.streamRevision,
        })
        void points.loadBalance()
        void assistants.loadRunningTasks()
        const current = session.value
        if (current) void workspace.loadSession(current)
      },
      onError: (error) => {
        recordClientEvent({
          level: 'ERROR', event: 'task_observation_failed', taskId,
          code: error.code, status: error.status, requestId: error.requestId ?? undefined,
        })
        actionError.value = error.message
      },
    })
  }

  function observe(taskId: string): void {
    restoreSequence += 1
    observeCurrent(taskId)
  }

  async function executePendingLocalActions(task: TaskDetail): Promise<void> {
    if (task.status !== 'WAITING_LOCAL' || executingLocalTaskIds.has(task.taskId)
      || blockedLocalTaskIds.has(task.taskId)) return
    executingLocalTaskIds.add(task.taskId)
    actionError.value = null
    try {
      const batch = await getLocalTaskActions(task.taskId)
      const currentSession = session.value
      if (currentSession?.sessionId !== task.sessionId) {
        throw new Error('当前会话已切换，稍后返回原会话将继续执行本地成果动作。')
      }
      const cached = cachedLocalResults.get(task.taskId)
      const results = cached?.batchId === batch.batchId
        ? cached.results
        : await executeLocalTaskBatch(batch, {
          taskId: task.taskId,
          session: currentSession,
        })
      cachedLocalResults.set(task.taskId, { batchId: batch.batchId, results })
      const completed = await completeLocalTaskActions(
        task.taskId,
        { batchId: batch.batchId, results },
      )
      cachedLocalResults.delete(task.taskId)
      const stillActive = session.value?.sessionId === task.sessionId
      if (stillActive) {
        workspace.setActiveTask(completed)
        startStream(completed.taskId)
      }
      await Promise.all([points.loadBalance(), assistants.loadRunningTasks()])
      const current = session.value
      if (current?.sessionId === task.sessionId) await workspace.loadSession(current)
    } catch (error) {
      if (session.value?.sessionId === task.sessionId) {
        const deterministic = error instanceof ClientApiError
          && error.status >= 400 && error.status < 500
        if (deterministic) {
          blockedLocalTaskIds.add(task.taskId)
          actionError.value = `本地成果提交失败，已停止自动重试：${apiErrorMessage(error)}`
        } else {
          actionError.value = apiErrorMessage(error)
        }
      }
    } finally {
      executingLocalTaskIds.delete(task.taskId)
    }
  }

  async function restore(sessionId: string): Promise<void> {
    const sequence = ++restoreSequence
    stopSubscriptions()
    const existing = workspace.activeTask
    if (existing?.sessionId === sessionId && ACTIVE_STATUSES.has(existing.status)) {
      if (sequence !== restoreSequence) return
      observeCurrent(existing.taskId)
      await executePendingLocalActions(existing)
      return
    }
    await assistants.loadRunningTasks()
    if (sequence !== restoreSequence) return
    if (assistants.runningTasksErrorMessage) {
      actionError.value = assistants.runningTasksErrorMessage
      return
    }
    const summary = assistants.runningTasks.find((task) => task.sessionId === sessionId)
    if (!summary) {
      workspace.setActiveTask(null)
      return
    }
    try {
      const detail = await getTask(summary.taskId)
      if (sequence !== restoreSequence) return
      workspace.setActiveTask(detail)
      observeCurrent(detail.taskId)
      await executePendingLocalActions(detail)
    } catch (error) {
      actionError.value = apiErrorMessage(error)
    }
  }

  async function cancel(taskId: string): Promise<void> {
    actionError.value = null
    try {
      const cancelled = await cancelTask({ taskId, reason: '用户在客户端中断' })
      blockedLocalTaskIds.delete(taskId)
      cachedLocalResults.delete(taskId)
      workspace.setActiveTask(cancelled)
      stop()
      await Promise.all([points.loadBalance(), assistants.loadRunningTasks()])
      if (session.value?.sessionId === cancelled.sessionId
        && assistants.runningTasks.some((task) => task.sessionId === cancelled.sessionId)) {
        await restore(cancelled.sessionId)
      }
    } catch (error) {
      actionError.value = apiErrorMessage(error)
    }
  }

  async function retry(taskId: string): Promise<void> {
    actionError.value = null
    try {
      const detail = await retryTask(taskId, newIdempotencyKey())
      workspace.setActiveTask(detail)
      observe(detail.taskId)
    } catch (error) {
      actionError.value = apiErrorMessage(error)
    }
  }

  onScopeDispose(stop)
  return { observe, restore, cancel, retry, stop }
}
