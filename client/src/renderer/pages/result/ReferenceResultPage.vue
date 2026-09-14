<script setup lang="ts">
/**
 * 把成果引用到另一个会话。
 *
 * 这是唯一打通会话隔离的入口（产品第 6 章），必须让用户明确知道后果并显式确认，
 * 契约里的 isolationBreachAcknowledged 就是这个确认。不默认勾选，也不静默执行。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { ResultFile } from '../../../api/contract/file'
import type { ChatSessionSummary } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { getResult, referenceResultToSession } from '../../../api/modules/file'
import { getRecentSessions } from '../../../api/modules/session'
import ModalShell from '../../components/shared/ModalShell.vue'
import RequestState from '../../components/shared/RequestState.vue'

const route = useRoute()
const router = useRouter()

const fileId = computed(() => String(route.params.fileId))
const file = ref<ResultFile | null>(null)
const sessions = ref<readonly ChatSessionSummary[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)

const targetSessionId = ref('')
const acknowledged = ref(false)
const suppressFuturePrompt = ref(false)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const canSubmit = computed(
  () => targetSessionId.value !== '' && acknowledged.value && !submitting.value,
)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    const [result, recent] = await Promise.all([getResult(fileId.value), getRecentSessions(30)])
    file.value = result
    /* 引用到来源会话没有意义，从候选里去掉。 */
    sessions.value = recent.filter((session) => session.sessionId !== result.sessionId)
  } catch (error) {
    file.value = null
    sessions.value = []
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  submitting.value = true
  submitError.value = null
  try {
    await referenceResultToSession({
      fileId: fileId.value,
      targetSessionId: targetSessionId.value,
      isolationBreachAcknowledged: acknowledged.value,
      suppressFuturePrompt: suppressFuturePrompt.value,
    })
    void router.replace({ name: 'workspace-session', params: { sessionId: targetSessionId.value } })
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="引用到其他会话" subtitle="这会把这份成果带进另一个会话的上下文" tone="warning" :width="500" @close="router.back()">
    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!file" state="error" :message="loadError" compact @retry="load" />

    <template v-else>
      <p class="reference__file dc-truncate">{{ file.fileName }}</p>

      <p class="dc-hint dc-hint--clay">
        会话之间默认互不可见。引用后，目标会话里的 dong虾 就能读到这份成果的内容。
      </p>

      <RequestState
        v-if="sessions.length === 0"
        state="empty"
        empty-title="没有其他会话"
        empty-description="先在别处开一个会话，再回来引用。"
        compact
      />

      <template v-else>
        <label class="dc-field">
          <span class="dc-label">引用到</span>
          <select v-model="targetSessionId" class="dc-input">
            <option value="">选择一个会话</option>
            <option v-for="session in sessions" :key="session.sessionId" :value="session.sessionId">
              {{ session.assistantName }} · {{ session.title }}
            </option>
          </select>
        </label>

        <label class="dc-check">
          <input v-model="acknowledged" type="checkbox" />
          <span class="dc-hint">我知道这会让目标会话读到这份成果的内容。</span>
        </label>

        <label class="dc-check">
          <input v-model="suppressFuturePrompt" type="checkbox" />
          <span class="dc-hint">以后引用成果时不再提醒我。</span>
        </label>
      </template>

      <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>
    </template>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSubmit" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        引用
      </button>
    </template>
  </ModalShell>
</template>

<style scoped>
.reference__file {
  margin-bottom: var(--dc-space-3);
  font-weight: 600;
}
</style>
