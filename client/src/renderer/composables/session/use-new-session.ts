import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { createSession, deleteSession } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'

const RECENT_SESSION_LIMIT = 8

/** 统一负责创建、客户端工作区初始化、失败清理与侧栏刷新。 */
export function useNewSession() {
  const router = useRouter()
  const assistants = useAssistantStore()
  const workspace = useWorkspaceStore()
  const creatingAssistantId = ref<string | null>(null)
  const createError = ref<string | null>(null)

  async function startSession(assistantId: string): Promise<void> {
    if (creatingAssistantId.value !== null) return
    creatingAssistantId.value = assistantId
    createError.value = null
    try {
      const session = await createSession({ assistantId })
      try {
        await window.dongclawDesktop?.bindSessionWorkspace(session.sessionId, null)
      } catch (bindingError) {
        try {
          await deleteSession(session.sessionId)
        } catch (cleanupError) {
          throw new Error(`会话初始化失败，且新会话清理失败：${apiErrorMessage(bindingError)}；${apiErrorMessage(cleanupError)}`)
        }
        throw bindingError
      }
      await workspace.loadSession(session)
      await Promise.all([
        assistants.loadSessions(assistantId),
        assistants.loadRecentSessions(RECENT_SESSION_LIMIT),
      ])
      void router.push({ name: 'workspace-session', params: { sessionId: session.sessionId } })
    } catch (error) {
      createError.value = apiErrorMessage(error)
    } finally {
      creatingAssistantId.value = null
    }
  }

  return { creatingAssistantId, createError, startSession }
}
