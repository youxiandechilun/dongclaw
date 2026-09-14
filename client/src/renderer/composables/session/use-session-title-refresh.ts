import type { ComputedRef, Ref } from 'vue'
import type { ChatSessionSummary } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { getSession } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'

const RECENT_SESSION_LIMIT = 8

export function useSessionTitleRefresh(
  session: ComputedRef<ChatSessionSummary | null>,
  actionError: Ref<string | null>,
): () => Promise<void> {
  const assistants = useAssistantStore()
  const workspace = useWorkspaceStore()
  return async () => {
    if (!session.value) return
    try {
      const refreshed = await getSession(session.value.sessionId)
      workspace.activeSession = refreshed
      await Promise.all([
        assistants.loadSessions(refreshed.assistantId),
        assistants.loadRecentSessions(RECENT_SESSION_LIMIT),
      ])
    } catch (error) {
      actionError.value = `消息已发送，但会话名称刷新失败：${apiErrorMessage(error)}`
    }
  }
}
