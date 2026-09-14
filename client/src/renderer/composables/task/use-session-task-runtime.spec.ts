import { computed, effectScope, ref } from 'vue'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { RunningTaskSummary, TaskDetail } from '../../../api/contract/task'
import type { ChatSessionSummary } from '../../../api/contract/session'
import { ClientApiError } from '../../../api/core/errors'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import { useSessionTaskRuntime } from './use-session-task-runtime'

const taskApi = vi.hoisted(() => ({
  getRunningTasks: vi.fn(),
  getTask: vi.fn(),
  getTaskStatus: vi.fn(),
  getLocalTaskActions: vi.fn(),
  completeLocalTaskActions: vi.fn(),
  cancelTask: vi.fn(),
  retryTask: vi.fn(),
  subscribeTaskEvents: vi.fn(() => ({ stop: vi.fn() })),
}))

const live = vi.hoisted(() => ({
  subscribe: vi.fn(() => ({ stop: vi.fn() })),
}))
const localActions = vi.hoisted(() => ({ execute: vi.fn() }))

vi.mock('../../../api/modules/task', () => taskApi)
vi.mock('../../../api/core/live-channel', () => ({ subscribeLive: live.subscribe }))
vi.mock('../../../api/core/client-log', () => ({ recordClientEvent: vi.fn() }))
vi.mock('../../utils/local-task-actions', () => ({
  executeLocalTaskBatch: localActions.execute,
}))

const SESSION_ID = '01HSESSION00000000000000000'
const TASK_ID = '01HTASK000000000000000000'

function detail(status: TaskDetail['status'] = 'RUNNING'): TaskDetail {
  return {
    taskId: TASK_ID,
    sessionId: SESSION_ID,
    assistantId: '01HASSISTANT00000000000000',
    assistantName: '测试dong虾',
    taskName: '恢复任务',
    status,
    steps: [],
    resultFiles: [],
    reservedPoints: '10',
    settledPoints: null,
    releasedPoints: null,
    failureReason: null,
    retryable: false,
    originChannelLabel: null,
    streamingText: '',
    streamRevision: 0,
    createdAt: '2026-08-16T23:00:00+08:00',
    finishedAt: null,
  }
}

function summary(): RunningTaskSummary {
  const task = detail()
  return {
    taskId: task.taskId,
    sessionId: task.sessionId,
    assistantId: task.assistantId,
    assistantName: task.assistantName,
    assistantAvatarUrl: null,
    taskName: task.taskName,
    status: task.status,
    originChannelLabel: null,
    updatedAt: task.createdAt,
  }
}

function session(): ChatSessionSummary {
  return {
    sessionId: SESSION_ID,
    assistantId: '01HASSISTANT00000000000000',
    assistantKind: 'OFFICIAL',
    assistantName: '测试dong虾',
    assistantAvatarUrl: null,
    title: '测试会话',
    lastActiveAt: '2026-08-16T23:00:00+08:00',
    pinned: false,
    unfinishedTaskCount: 1,
  }
}

describe('会话任务刷新恢复', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('从后端进行中任务恢复当前会话并重新订阅', async () => {
    taskApi.getRunningTasks.mockResolvedValue([summary()])
    taskApi.getTask.mockResolvedValue(detail())
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(
      computed(() => null),
      actionError,
    ))

    await runtime?.restore(SESSION_ID)

    expect(useWorkspaceStore().activeTask?.taskId).toBe(TASK_ID)
    expect(taskApi.getTask).toHaveBeenCalledWith(TASK_ID)
    expect(live.subscribe).toHaveBeenCalledOnce()
    expect(taskApi.subscribeTaskEvents).toHaveBeenCalledWith(TASK_ID, expect.any(Object))
    expect(actionError.value).toBeNull()
    scope.stop()
  })

  it('进行中接口失败时保留真实错误而不是显示空任务', async () => {
    taskApi.getRunningTasks.mockRejectedValue(new Error('任务服务暂时不可用'))
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(
      computed(() => null),
      actionError,
    ))

    await runtime?.restore(SESSION_ID)

    expect(useAssistantStore().runningTasksState).toBe('error')
    expect(actionError.value).toContain('任务服务暂时不可用')
    expect(live.subscribe).not.toHaveBeenCalled()
    scope.stop()
  })

  it('只在服务端完成结算后停止观察，失败中间态仍继续取最终消息', () => {
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(computed(() => null), actionError))

    runtime?.observe(TASK_ID)

    interface SubscriptionOptions {
      readonly isTerminal: (status: TaskDetail['status']) => boolean
    }
    const calls = (live.subscribe as unknown as {
      readonly mock: { readonly calls: readonly [SubscriptionOptions][] }
    }).mock.calls
    const options = calls[0]?.[0]
    expect(options).toBeDefined()
    if (!options) throw new Error('任务订阅参数缺失')
    expect(options.isTerminal('FAILED')).toBe(false)
    expect(options.isTerminal('SUCCEEDED')).toBe(false)
    expect(options.isTerminal('SETTLED')).toBe(true)
    scope.stop()
  })

  it('直接追加服务端真实分片，并拒绝旧轮询快照覆盖新正文', () => {
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(computed(() => null), actionError))
    const workspace = useWorkspaceStore()
    workspace.setActiveTask(detail())

    runtime?.observe(TASK_ID)

    interface StreamOptions {
      readonly onEvent: (event: {
        readonly type: 'SNAPSHOT' | 'DELTA' | 'PROVIDER_FINISHED'
        readonly text: string
        readonly revision: number
      }) => void
    }
    const streamCalls = (taskApi.subscribeTaskEvents as unknown as {
      readonly mock: { readonly calls: readonly [[string, StreamOptions]] }
    }).mock.calls
    streamCalls[0]?.[1].onEvent({ type: 'DELTA', text: '你', revision: 1 })
    streamCalls[0]?.[1].onEvent({ type: 'DELTA', text: '好', revision: 2 })
    expect(workspace.activeTask?.streamingText).toBe('你好')

    interface PollOptions {
      readonly onUpdate: (result: {
        readonly state: TaskDetail['status']
        readonly payload: TaskDetail
        readonly nextPollAfterMs: number
      }) => void
    }
    const pollCalls = (live.subscribe as unknown as {
      readonly mock: { readonly calls: readonly [PollOptions][] }
    }).mock.calls
    pollCalls[0]?.[0].onUpdate({
      state: 'RUNNING', payload: detail(), nextPollAfterMs: 500,
    })
    expect(workspace.activeTask?.streamingText).toBe('你好')
    expect(workspace.activeTask?.streamRevision).toBe(2)
    scope.stop()
  })

  it('重复观察同一任务时复用订阅，不重复建立事件流', () => {
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(computed(() => null), actionError))

    runtime?.observe(TASK_ID)
    runtime?.observe(TASK_ID)

    expect(live.subscribe).toHaveBeenCalledOnce()
    expect(taskApi.subscribeTaskEvents).toHaveBeenCalledOnce()
    scope.stop()
  })

  it('切换会话后旧成果动作完成不会覆盖新会话任务', async () => {
    let finishLocalAction: (value: readonly never[]) => void = () => undefined
    localActions.execute.mockReturnValue(new Promise((resolve) => {
      finishLocalAction = resolve
    }))
    taskApi.getLocalTaskActions.mockResolvedValue({
      batchId: '01HBATCH00000000000000000',
      taskId: TASK_ID,
      sessionId: SESSION_ID,
      actions: [],
    })
    taskApi.completeLocalTaskActions.mockResolvedValue(detail('RUNNING'))
    taskApi.getRunningTasks.mockResolvedValue([])
    const currentSession = ref<ChatSessionSummary | null>(session())
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(
      computed(() => currentSession.value), actionError,
    ))
    const workspace = useWorkspaceStore()
    workspace.setActiveTask(detail('WAITING_LOCAL'))
    runtime?.observe(TASK_ID)

    interface PollOptions {
      readonly onUpdate: (result: {
        readonly state: TaskDetail['status']
        readonly payload: TaskDetail
        readonly nextPollAfterMs: number
      }) => void
    }
    const pollCalls = (live.subscribe as unknown as {
      readonly mock: { readonly calls: readonly [PollOptions][] }
    }).mock.calls
    pollCalls[0]?.[0].onUpdate({
      state: 'WAITING_LOCAL', payload: detail('WAITING_LOCAL'), nextPollAfterMs: 500,
    })
    await vi.waitFor(() => expect(localActions.execute).toHaveBeenCalledOnce())

    const nextTask = { ...detail(), taskId: '01HNEWTASK0000000000000000', sessionId: '01HNEWSESSION0000000000000' }
    currentSession.value = null
    workspace.setActiveTask(nextTask)
    finishLocalAction([])

    await vi.waitFor(() => expect(taskApi.completeLocalTaskActions).toHaveBeenCalledOnce())
    expect(workspace.activeTask?.taskId).toBe(nextTask.taskId)
    expect(actionError.value).toBeNull()
    scope.stop()
  })

  it('本地动作完成请求被参数校验拒绝后停止自动重试', async () => {
    taskApi.getLocalTaskActions.mockResolvedValue({
      batchId: '01HBATCH00000000000000000',
      taskId: TASK_ID,
      sessionId: SESSION_ID,
      actions: [],
    })
    localActions.execute.mockResolvedValue([])
    taskApi.completeLocalTaskActions.mockRejectedValue(new ClientApiError({
      message: '请求参数不符合要求',
      status: 400,
      code: 'COMMON_VALIDATION_FAILED',
    }))
    const currentSession = ref<ChatSessionSummary | null>(session())
    const scope = effectScope()
    const actionError = ref<string | null>(null)
    const runtime = scope.run(() => useSessionTaskRuntime(
      computed(() => currentSession.value), actionError,
    ))
    const workspace = useWorkspaceStore()
    workspace.setActiveTask(detail('WAITING_LOCAL'))
    runtime?.observe(TASK_ID)

    interface PollOptions {
      readonly onUpdate: (result: {
        readonly state: TaskDetail['status']
        readonly payload: TaskDetail
        readonly nextPollAfterMs: number
      }) => void
    }
    const pollCalls = (live.subscribe as unknown as {
      readonly mock: { readonly calls: readonly [PollOptions][] }
    }).mock.calls
    const waiting = {
      state: 'WAITING_LOCAL' as const,
      payload: detail('WAITING_LOCAL'),
      nextPollAfterMs: 500,
    }
    pollCalls[0]?.[0].onUpdate(waiting)
    await vi.waitFor(() => expect(taskApi.completeLocalTaskActions).toHaveBeenCalledOnce())
    expect(actionError.value).toContain('已停止自动重试')

    pollCalls[0]?.[0].onUpdate(waiting)
    await Promise.resolve()
    expect(localActions.execute).toHaveBeenCalledOnce()
    expect(taskApi.completeLocalTaskActions).toHaveBeenCalledOnce()
    scope.stop()
  })
})
