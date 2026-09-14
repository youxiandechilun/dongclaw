import { ref, type ComputedRef } from 'vue'
import type { SessionContextStatus } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { compactSessionContext, getSessionContext } from '../../../api/modules/session'

export function useSessionContext(sessionId: ComputedRef<string>) {
  const status = ref<SessionContextStatus | null>(null)
  const loading = ref(false)
  const compacting = ref(false)
  const errorMessage = ref<string | null>(null)

  async function load(): Promise<void> {
    if (!sessionId.value) return
    loading.value = true
    errorMessage.value = null
    try {
      status.value = await getSessionContext(sessionId.value)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
    } finally {
      loading.value = false
    }
  }

  async function compact(): Promise<void> {
    if (compacting.value) return
    compacting.value = true
    errorMessage.value = null
    try {
      status.value = await compactSessionContext(sessionId.value)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
    } finally {
      compacting.value = false
    }
  }

  return { status, loading, compacting, errorMessage, load, compact }
}
