import { computed, ref, type ComputedRef } from 'vue'
import { useRouter } from 'vue-router'
import type { ChatSessionSummary } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { deleteSession } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'

export function useSessionDelete(
  extraSessions: ComputedRef<readonly ChatSessionSummary[]>,
  recentSessionLimit: number,
) {
  const router = useRouter()
  const assistants = useAssistantStore()
  const workspace = useWorkspaceStore()
  const targetId = ref<string | null>(null)
  const deleting = ref(false)
  const errorMessage = ref<string | null>(null)

  const targetTitle = computed(() => {
    if (!targetId.value) return ''
    const assistantIds = [
      ...assistants.officialAssistants.map((item) => item.assistantId),
      ...assistants.customAssistants.map((item) => item.assistantId),
    ]
    const sessions = [
      ...assistants.recentSessions,
      ...assistantIds.flatMap((assistantId) => assistants.sessionsOf(assistantId)),
      ...extraSessions.value,
    ]
    return sessions.find((item) => item.sessionId === targetId.value)?.title
      ?? (workspace.activeSession?.sessionId === targetId.value
        ? workspace.activeSession.title : null)
      ?? '这个会话'
  })

  function request(sessionId: string): void {
    targetId.value = sessionId
    errorMessage.value = null
  }

  function cancel(): void {
    if (deleting.value) return
    targetId.value = null
    errorMessage.value = null
  }

  async function confirm(): Promise<void> {
    const sessionId = targetId.value
    if (!sessionId || deleting.value) return
    deleting.value = true
    errorMessage.value = null
    try {
      await deleteSession(sessionId)
      await Promise.all([
        assistants.loadRecentSessions(recentSessionLimit),
        assistants.loadRunningTasks(),
        ...assistants.expandedAssistantIds.map((id) => assistants.loadSessions(id)),
      ])
      if (workspace.activeSession?.sessionId === sessionId) {
        workspace.resetForSession(null)
        await router.push({ name: 'workspace' })
      }
      targetId.value = null
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
    } finally {
      deleting.value = false
    }
  }

  return { targetId, targetTitle, deleting, errorMessage, request, cancel, confirm }
}
