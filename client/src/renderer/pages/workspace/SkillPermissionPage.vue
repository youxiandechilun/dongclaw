<script setup lang="ts">
/**
 * Skill 首次使用授权。权限项与解释由服务端下发，客户端不预设权限清单。
 * 拒绝授权时任务不会执行，也不会扣费。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { SkillPermissionPrompt } from '../../../api/contract/task'
import { apiErrorMessage } from '../../../api/core/errors'
import { taskEndpoints } from '../../../api/endpoints'
import { getSkillPermissionPrompt, resolveSkillPermission } from '../../../api/modules/task'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()

const promptId = computed(() => String(route.params.promptId))
const prompt = ref<SkillPermissionPrompt | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const rememberForSession = ref(false)
const submitting = ref(false)
const submitError = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    prompt.value = await getSkillPermissionPrompt(promptId.value)
  } catch (error) {
    prompt.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function resolve(granted: boolean): Promise<void> {
  submitting.value = true
  submitError.value = null
  try {
    await resolveSkillPermission(
      { promptId: promptId.value, granted, rememberForSession: rememberForSession.value },
      newIdempotencyKey(),
    )

    router.back()
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell
    :title="prompt ? `${prompt.skillName} 需要以下权限` : 'Skill 权限授权'"
    subtitle="首次使用时需要你确认"
    tone="warning"
    :width="500"
    @close="resolve(false)"
  >
    <EndpointNotice method="GET" :endpoint="taskEndpoints.permissionPrompt(promptId)" />

    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!prompt" state="error" :message="loadError" compact @retry="load" />

    <template v-else>
      <ul class="permissions">
        <li v-for="permission in prompt.permissions" :key="permission.key" class="permissions__row">
          <p class="permissions__label">{{ permission.label }}</p>
          <p class="dc-hint">{{ permission.explanation }}</p>
        </li>
      </ul>

      <label class="dc-check">
        <input v-model="rememberForSession" type="checkbox" />
        <span class="dc-hint">本次会话内不再询问</span>
      </label>

      <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>
    </template>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" :disabled="submitting" @click="resolve(false)">
        拒绝
      </button>
      <button class="dc-button dc-button--primary" type="button" :disabled="submitting || !prompt" @click="resolve(true)">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        允许
      </button>
    </template>
  </ModalShell>
</template>

<style scoped>
.permissions {
  display: grid;
  gap: var(--dc-space-3);
  margin-bottom: var(--dc-space-4);
}

.permissions__row {
  display: grid;
  gap: 2px;
  padding: var(--dc-space-3);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
}

.permissions__label {
  font-weight: 600;
}
</style>
