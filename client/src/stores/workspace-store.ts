import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { ChatMessage, ChatSessionSummary, SessionOpening } from '../api/contract/session'
import type { ResultFile, SessionMaterial } from '../api/contract/file'
import type { PointsEstimate, TaskDetail } from '../api/contract/task'
import { apiErrorMessage } from '../api/core/errors'
import { getMessages, getSessionOpening } from '../api/modules/session'
import { getResults, getSessionMaterials } from '../api/modules/file'
import { useConnectionStore } from './connection-store'

/**
 * 当前会话工作室状态。
 *
 * 会话隔离（产品第 6 章）在这里落地：切换会话时消息、资料、任务与预估全部清空，
 * 不复用上一会话的任何内容。
 */
export type WorkspaceLoadState = 'idle' | 'loading' | 'ready' | 'empty' | 'error'

const MESSAGE_PAGE_SIZE = 30

export const useWorkspaceStore = defineStore('workspace', () => {
  const activeSession = ref<ChatSessionSummary | null>(null)
  const messages = ref<readonly ChatMessage[]>([])
  const materials = ref<readonly SessionMaterial[]>([])
  const results = ref<readonly ResultFile[]>([])
  const opening = ref<SessionOpening | null>(null)
  const activeTask = ref<TaskDetail | null>(null)
  const pendingEstimate = ref<PointsEstimate | null>(null)
  const hasMoreMessages = ref(false)
  const nextCursor = ref<string | null>(null)

  const state = ref<WorkspaceLoadState>('idle')
  const errorMessage = ref<string | null>(null)
  const openingErrorMessage = ref<string | null>(null)
  const materialsErrorMessage = ref<string | null>(null)
  const resultsErrorMessage = ref<string | null>(null)
  const sending = ref(false)

  const isEmptySession = computed(() => state.value === 'empty' || messages.value.length === 0)

  function resetForSession(session: ChatSessionSummary | null): void {
    activeSession.value = session
    messages.value = []
    materials.value = []
    results.value = []
    opening.value = null
    activeTask.value = null
    pendingEstimate.value = null
    hasMoreMessages.value = false
    nextCursor.value = null
    state.value = 'idle'
    errorMessage.value = null
    openingErrorMessage.value = null
    materialsErrorMessage.value = null
    resultsErrorMessage.value = null
  }

  async function loadSession(session: ChatSessionSummary): Promise<void> {
    const connection = useConnectionStore()
    resetForSession(session)
    state.value = 'loading'
    try {
      const page = await getMessages({ sessionId: session.sessionId, pageSize: MESSAGE_PAGE_SIZE })
      messages.value = page.items
      hasMoreMessages.value = page.hasMore
      nextCursor.value = page.nextCursor
      state.value = page.items.length === 0 ? 'empty' : 'ready'
      connection.recordRequestOutcome(null)
      if (page.items.length === 0) await loadOpening(session.sessionId)
      await Promise.all([loadMaterials(session.sessionId), loadResults(session.sessionId)])
    } catch (error) {
      messages.value = []
      errorMessage.value = apiErrorMessage(error)
      state.value = 'error'
      connection.recordRequestOutcome(error)
    }
  }

  /** 空会话的问候语与建议任务由服务端下发，不在客户端写死。 */
  async function loadOpening(sessionId: string): Promise<void> {
    const connection = useConnectionStore()
    openingErrorMessage.value = null
    try {
      opening.value = await getSessionOpening(sessionId)
      connection.recordRequestOutcome(null)
    } catch (error) {
      opening.value = null
      openingErrorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    }
  }

  async function loadMaterials(sessionId: string): Promise<void> {
    const connection = useConnectionStore()
    materialsErrorMessage.value = null
    try {
      materials.value = await getSessionMaterials(sessionId)
      connection.recordRequestOutcome(null)
    } catch (error) {
      materialsErrorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    }
  }

  async function loadResults(sessionId: string): Promise<void> {
    resultsErrorMessage.value = null
    try {
      const page = await getResults({
        pageNo: 1, pageSize: 100, sessionId,
        sortBy: 'CREATED_AT', sortDirection: 'DESC',
      })
      results.value = page.items
    } catch (error) {
      results.value = []
      resultsErrorMessage.value = apiErrorMessage(error)
    }
  }

  async function loadOlderMessages(): Promise<void> {
    const session = activeSession.value
    if (!session || !hasMoreMessages.value || nextCursor.value === null) return
    const connection = useConnectionStore()
    try {
      const page = await getMessages({
        sessionId: session.sessionId,
        beforeMessageId: nextCursor.value,
        pageSize: MESSAGE_PAGE_SIZE,
      })
      messages.value = [...page.items, ...messages.value]
      hasMoreMessages.value = page.hasMore
      nextCursor.value = page.nextCursor
      connection.recordRequestOutcome(null)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    }
  }

  function setPendingEstimate(estimate: PointsEstimate | null): void {
    pendingEstimate.value = estimate
  }

  function setActiveTask(task: TaskDetail | null): void {
    activeTask.value = task
  }

  return {
    activeSession,
    messages,
    materials,
    results,
    opening,
    activeTask,
    pendingEstimate,
    hasMoreMessages,
    state,
    errorMessage,
    openingErrorMessage,
    materialsErrorMessage,
    resultsErrorMessage,
    sending,
    isEmptySession,
    resetForSession,
    loadSession,
    loadOpening,
    loadMaterials,
    loadResults,
    loadOlderMessages,
    setPendingEstimate,
    setActiveTask,
  }
})
