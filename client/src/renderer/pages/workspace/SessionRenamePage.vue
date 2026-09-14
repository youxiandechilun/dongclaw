<script setup lang="ts">
/**
 * 会话重命名。真实 PATCH 请求，成功后刷新侧栏该助手的会话列表。
 * 目标接口 PATCH /api/client/v1/sessions/{sessionId}/title
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { sessionEndpoints } from '../../../api/endpoints'
import { getSession, renameSession } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()
const assistants = useAssistantStore()

const sessionId = computed(() => String(route.params.sessionId))
const title = ref('')
const assistantId = ref<string | null>(null)
const loading = ref(true)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

const canSubmit = computed(() => title.value.trim().length > 0 && !submitting.value)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    const session = await getSession(sessionId.value)
    title.value = session.title
    assistantId.value = session.assistantId
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await renameSession({ sessionId: sessionId.value, title: title.value.trim() })
    if (assistantId.value) await assistants.loadSessions(assistantId.value)
    await assistants.loadRecentSessions(8)
    router.back()
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="重命名会话" :width="420" @close="router.back()">
    <EndpointNotice method="PATCH" :endpoint="sessionEndpoints.rename(sessionId)" />

    <label class="dc-field">
      <span class="dc-label">会话名称</span>
      <input v-model="title" class="dc-input" type="text" maxlength="60" :disabled="loading" />
    </label>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSubmit" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        保存
      </button>
    </template>
  </ModalShell>
</template>
