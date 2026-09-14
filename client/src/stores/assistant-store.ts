import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { CustomAssistant, OfficialAssistant } from '../api/contract/assistant'
import type { ChatSessionSummary } from '../api/contract/session'
import type { RunningTaskSummary } from '../api/contract/task'
import { apiErrorMessage } from '../api/core/errors'
import { getCustomAssistants, getOfficialCatalog } from '../api/modules/assistant'
import { getRecentSessions, getSessionsByAssistant } from '../api/modules/session'
import { getRunningTasks } from '../api/modules/task'
import { useConnectionStore } from './connection-store'

/**
 * 助手树数据源。
 *
 * 官方十只与自定义助手全部来自真实接口，客户端不写死任何一只。
 * 请求失败时列表保持为空并记录错误，页面呈现真实失败态。
 */
export type TreeLoadState = 'idle' | 'loading' | 'ready' | 'error'
export type CollectionLoadState = 'idle' | 'loading' | 'ready' | 'error'

export const useAssistantStore = defineStore('assistant', () => {
  const officialCatalogVersion = ref<string | null>(null)
  const officialAssistants = ref<readonly OfficialAssistant[]>([])
  const customAssistants = ref<readonly CustomAssistant[]>([])
  const runningTasks = ref<readonly RunningTaskSummary[]>([])
  const recentSessions = ref<readonly ChatSessionSummary[]>([])
  /** 每只助手展开后的会话列表，按 assistantId 存放。 */
  const sessionsByAssistant = ref<Readonly<Record<string, readonly ChatSessionSummary[]>>>({})
  const expandedAssistantIds = ref<readonly string[]>([])

  const state = ref<TreeLoadState>('idle')
  const errorMessage = ref<string | null>(null)
  const runningTasksState = ref<CollectionLoadState>('idle')
  const runningTasksErrorMessage = ref<string | null>(null)
  const recentSessionsState = ref<CollectionLoadState>('idle')
  const recentSessionsErrorMessage = ref<string | null>(null)
  const sessionStateByAssistant = ref<Readonly<Record<string, CollectionLoadState>>>({})
  const sessionErrorByAssistant = ref<Readonly<Record<string, string | null>>>({})

  /**
   * 创建向导的跨页草稿。只保存服务端已经确认过的向导会话 id 与用户在
   * 取名、选头像两步的选择，最终仍由服务端创建助手。刷新后向导会话 id
   * 用于续接同一个向导，避免用户重头回答。
   */
  const wizardSessionId = ref<string | null>(null)
  const wizardDraftName = ref<string | null>(null)
  const wizardDraftAvatarResourceId = ref<string | null>(null)

  function setWizardSession(id: string | null): void {
    wizardSessionId.value = id
  }

  function setWizardDraftName(name: string | null): void {
    wizardDraftName.value = name
  }

  function setWizardDraftAvatar(resourceId: string | null): void {
    wizardDraftAvatarResourceId.value = resourceId
  }

  /** 创建成功或用户放弃后清空草稿，避免下次进入向导带着旧数据。 */
  function clearWizardDraft(): void {
    wizardSessionId.value = null
    wizardDraftName.value = null
    wizardDraftAvatarResourceId.value = null
  }

  /** 停用的官方助手不出现在新建会话可选列表中，但历史会话仍可查看。 */
  const selectableOfficialAssistants = computed(() =>
    officialAssistants.value.filter((assistant) => assistant.enabled),
  )

  const hasCustomAssistants = computed(() => customAssistants.value.length > 0)
  const runningTaskCount = computed(() => runningTasks.value.length)

  function isExpanded(assistantId: string): boolean {
    return expandedAssistantIds.value.includes(assistantId)
  }

  function toggleExpanded(assistantId: string, accordion: boolean): void {
    if (isExpanded(assistantId)) {
      expandedAssistantIds.value = expandedAssistantIds.value.filter((id) => id !== assistantId)
      return
    }
    expandedAssistantIds.value = accordion ? [assistantId] : [...expandedAssistantIds.value, assistantId]
    void loadSessions(assistantId)
  }

  async function loadTree(): Promise<void> {
    const connection = useConnectionStore()
    state.value = 'loading'
    errorMessage.value = null
    try {
      const [catalog, custom] = await Promise.all([
        getOfficialCatalog(officialCatalogVersion.value ?? undefined),
        getCustomAssistants(),
      ])
      officialCatalogVersion.value = catalog.catalogVersion
      officialAssistants.value = catalog.assistants
      customAssistants.value = custom
      state.value = 'ready'
      connection.recordRequestOutcome(null)
    } catch (error) {
      officialAssistants.value = []
      customAssistants.value = []
      errorMessage.value = apiErrorMessage(error)
      state.value = 'error'
      connection.recordRequestOutcome(error)
    }
  }

  /** 进行中分组：无未完成任务时后端返回空数组，分组不渲染。 */
  async function loadRunningTasks(): Promise<void> {
    const connection = useConnectionStore()
    runningTasksState.value = 'loading'
    runningTasksErrorMessage.value = null
    try {
      runningTasks.value = await getRunningTasks()
      runningTasksState.value = 'ready'
      connection.recordRequestOutcome(null)
    } catch (error) {
      runningTasksErrorMessage.value = apiErrorMessage(error)
      runningTasksState.value = 'error'
      connection.recordRequestOutcome(error)
    }
  }

  async function loadRecentSessions(limit: number): Promise<void> {
    const connection = useConnectionStore()
    recentSessionsState.value = 'loading'
    recentSessionsErrorMessage.value = null
    try {
      recentSessions.value = await getRecentSessions(limit)
      recentSessionsState.value = 'ready'
      connection.recordRequestOutcome(null)
    } catch (error) {
      recentSessionsErrorMessage.value = apiErrorMessage(error)
      recentSessionsState.value = 'error'
      connection.recordRequestOutcome(error)
    }
  }

  async function loadSessions(assistantId: string): Promise<void> {
    const connection = useConnectionStore()
    sessionStateByAssistant.value = {
      ...sessionStateByAssistant.value,
      [assistantId]: 'loading',
    }
    sessionErrorByAssistant.value = {
      ...sessionErrorByAssistant.value,
      [assistantId]: null,
    }
    try {
      const sessions = await getSessionsByAssistant(assistantId)
      sessionsByAssistant.value = { ...sessionsByAssistant.value, [assistantId]: sessions }
      sessionStateByAssistant.value = {
        ...sessionStateByAssistant.value,
        [assistantId]: 'ready',
      }
      connection.recordRequestOutcome(null)
    } catch (error) {
      sessionStateByAssistant.value = {
        ...sessionStateByAssistant.value,
        [assistantId]: 'error',
      }
      sessionErrorByAssistant.value = {
        ...sessionErrorByAssistant.value,
        [assistantId]: apiErrorMessage(error),
      }
      connection.recordRequestOutcome(error)
    }
  }

  function sessionsOf(assistantId: string): readonly ChatSessionSummary[] {
    return sessionsByAssistant.value[assistantId] ?? []
  }

  function sessionStateOf(assistantId: string): CollectionLoadState {
    return sessionStateByAssistant.value[assistantId] ?? 'idle'
  }

  function sessionErrorOf(assistantId: string): string | null {
    return sessionErrorByAssistant.value[assistantId] ?? null
  }

  return {
    officialCatalogVersion,
    officialAssistants,
    customAssistants,
    runningTasks,
    recentSessions,
    expandedAssistantIds,
    state,
    errorMessage,
    runningTasksState,
    runningTasksErrorMessage,
    recentSessionsState,
    recentSessionsErrorMessage,
    wizardSessionId,
    wizardDraftName,
    wizardDraftAvatarResourceId,
    setWizardSession,
    setWizardDraftName,
    setWizardDraftAvatar,
    clearWizardDraft,
    selectableOfficialAssistants,
    hasCustomAssistants,
    runningTaskCount,
    isExpanded,
    toggleExpanded,
    loadTree,
    loadRunningTasks,
    loadRecentSessions,
    loadSessions,
    sessionsOf,
    sessionStateOf,
    sessionErrorOf,
  }
})
