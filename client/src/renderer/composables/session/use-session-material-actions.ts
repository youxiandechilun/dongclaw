import type { ComputedRef, Ref } from 'vue'
import type { ChatSessionSummary } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { removeSessionMaterial, uploadSessionMaterial } from '../../../api/modules/file'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import { newIdempotencyKey } from '../../utils/idempotency'

interface SessionMaterialActions {
  readonly upload: (file: File) => Promise<void>
  readonly remove: (materialId: string) => Promise<void>
}

export function useSessionMaterialActions(
  session: ComputedRef<ChatSessionSummary | null>,
  actionError: Ref<string | null>,
): SessionMaterialActions {
  const workspace = useWorkspaceStore()
  const upload = async (file: File): Promise<void> => {
    if (!session.value) return
    actionError.value = null
    try {
      await uploadSessionMaterial(session.value.sessionId, file, newIdempotencyKey())
      await workspace.loadMaterials(session.value.sessionId)
    } catch (error) {
      actionError.value = apiErrorMessage(error)
    }
  }
  const remove = async (materialId: string): Promise<void> => {
    if (!session.value) return
    actionError.value = null
    try {
      await removeSessionMaterial(session.value.sessionId, materialId)
      await workspace.loadMaterials(session.value.sessionId)
    } catch (error) {
      actionError.value = apiErrorMessage(error)
    }
  }
  return { upload, remove }
}
