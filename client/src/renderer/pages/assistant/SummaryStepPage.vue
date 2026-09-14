<script setup lang="ts">
/**
 * 创建确认。展示服务端生成的角色指令草稿供用户过目，确认后真实创建。
 * 目标接口 POST /api/client/v1/assistants/custom
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { WizardSession } from '../../../api/contract/assistant'
import { apiErrorMessage } from '../../../api/core/errors'
import { assistantEndpoints } from '../../../api/endpoints'
import { createCustomAssistant, getWizardSession } from '../../../api/modules/assistant'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import WizardStepper from '../../components/shared/WizardStepper.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()
const assistants = useAssistantStore()

const wizard = ref<WizardSession | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const name = computed(() => assistants.wizardDraftName ?? wizard.value?.draftName ?? null)
const avatarResourceId = computed(() => assistants.wizardDraftAvatarResourceId)
const canCreate = computed(
  () => name.value !== null && avatarResourceId.value !== null && wizard.value !== null && !submitting.value,
)

async function load(): Promise<void> {
  const id = assistants.wizardSessionId
  if (id === null) {
    loading.value = false
    loadError.value = '没有进行中的创建向导，请从头开始。'
    return
  }
  loading.value = true
  loadError.value = null
  try {
    wizard.value = await getWizardSession(id)
  } catch (error) {
    wizard.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function create(): Promise<void> {
  const session = wizard.value
  if (!session || name.value === null || avatarResourceId.value === null) return
  submitting.value = true
  submitError.value = null
  try {
    const assistant = await createCustomAssistant(
      {
        wizardSessionId: session.wizardSessionId,
        name: name.value,
        avatarResourceId: avatarResourceId.value,
      },
      newIdempotencyKey(),
    )
    assistants.clearWizardDraft()
    await assistants.loadTree()
    void router.replace({ name: 'assistant-created', params: { assistantId: assistant.assistantId } })
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="summary">
    <PageHeader title="确认创建" description="确认后可以随时在角色指令里继续调整" />
    <WizardStepper :active="4" />

    <div class="summary__body dc-scroll">
      <EndpointNotice method="POST" :endpoint="assistantEndpoints.createCustom" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!wizard" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <section class="dc-card summary__card">
          <p class="dc-section-label">名称</p>
          <p>{{ name ?? '未设置' }}</p>
        </section>

        <section v-if="wizard.confirmedFields.length > 0" class="dc-card summary__card">
          <p class="dc-section-label">已确认信息</p>
          <p v-for="field in wizard.confirmedFields" :key="field.key">
            <span class="dc-hint">{{ field.label }}</span>
            <span class="summary__value">{{ field.value }}</span>
          </p>
        </section>

        <section v-if="wizard.draftRoleInstruction" class="dc-card summary__card">
          <p class="dc-section-label">角色指令草稿</p>
          <p class="summary__instruction">{{ wizard.draftRoleInstruction }}</p>
        </section>

        <p v-if="avatarResourceId === null" class="dc-hint dc-hint--clay">还没有选择头像。</p>
        <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>
      </template>
    </div>

    <footer class="summary__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'assistant-create-avatar' })">
        上一步
      </button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canCreate" @click="create">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        创建
      </button>
    </footer>
  </div>
</template>

<style scoped>
.summary {
  display: grid;
  min-height: 0;
  grid-template-rows: auto auto minmax(0, 1fr) auto;
}

.summary__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
  max-width: 720px;
}

.summary__card {
  display: grid;
  gap: var(--dc-space-2);
}

.summary__value {
  display: block;
}

.summary__instruction {
  line-height: var(--dc-leading-relaxed);
  white-space: pre-wrap;
}

.summary__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
