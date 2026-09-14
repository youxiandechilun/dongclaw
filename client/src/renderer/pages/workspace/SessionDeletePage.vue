<script setup lang="ts">
/**
 * 删除会话。不可逆操作，需要用户显式确认，并明确说明连带删除的内容。
 * 目标接口 DELETE /api/client/v1/sessions/{sessionId}
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { sessionEndpoints } from '../../../api/endpoints'
import { deleteSession, getSession } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()
const assistants = useAssistantStore()
const workspace = useWorkspaceStore()

const sessionId = computed(() => String(route.params.sessionId))
const sessionTitle = ref<string | null>(null)
const assistantId = ref<string | null>(null)
const confirmed = ref(false)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  try {
    const session = await getSession(sessionId.value)
    sessionTitle.value = session.title
    assistantId.value = session.assistantId
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  }
}

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await deleteSession(sessionId.value)
    if (workspace.activeSession?.sessionId === sessionId.value) workspace.resetForSession(null)
    if (assistantId.value) await assistants.loadSessions(assistantId.value)
    await assistants.loadRecentSessions(8)
    void router.replace({ name: 'workspace' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="删除会话" tone="danger" :width="440" @close="router.back()">
    <EndpointNotice method="DELETE" :endpoint="sessionEndpoints.remove(sessionId)" />

    <p>确定删除会话「{{ sessionTitle ?? sessionId }}」吗？</p>
    <p class="dc-hint dc-hint--danger">
      会话消息与本会话内上传的资料会一并删除，操作不可撤销。已生成的成果文件保留在成果区。
    </p>

    <label class="dc-check">
      <input v-model="confirmed" type="checkbox" />
      <span class="dc-hint">我确认删除这个会话</span>
    </label>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button
        class="dc-button dc-button--danger"
        type="button"
        :disabled="!confirmed || submitting"
        @click="submit"
      >
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        删除
      </button>
    </template>
  </ModalShell>
</template>
