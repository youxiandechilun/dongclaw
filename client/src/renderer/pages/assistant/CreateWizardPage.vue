<script setup lang="ts">
/**
 * 创建 dong虾 向导（产品第 7 章）。AI 引导对话，一次只问一个主题。
 *
 * 提问内容、可点选示例回答、已确认字段全部由服务端下发；
 * 客户端不预设问题脚本，也不本地推进步骤。步骤到 NAME 时进入取名页。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { WizardSession } from '../../../api/contract/assistant'
import { apiErrorMessage } from '../../../api/core/errors'
import { assistantEndpoints } from '../../../api/endpoints'
import { getWizardSession, replyToWizard, startWizardSession } from '../../../api/modules/assistant'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import WizardStepper from '../../components/shared/WizardStepper.vue'

const router = useRouter()
const assistants = useAssistantStore()

const wizard = ref<WizardSession | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const reply = ref('')
const replying = ref(false)
const replyError = ref<string | null>(null)

const canReply = computed(() => reply.value.trim().length > 0 && !replying.value)

async function start(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    /* 已有未完成向导时续用，避免用户丢失前面的回答。 */
    const existingId = assistants.wizardSessionId
    wizard.value = existingId ? await getWizardSession(existingId) : await startWizardSession()
    assistants.setWizardSession(wizard.value.wizardSessionId)
  } catch (error) {
    wizard.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function send(content: string): Promise<void> {
  const current = wizard.value
  if (!current) return
  replying.value = true
  replyError.value = null
  try {
    wizard.value = await replyToWizard({ wizardSessionId: current.wizardSessionId, content })
    reply.value = ''
  } catch (error) {
    replyError.value = apiErrorMessage(error)
  } finally {
    replying.value = false
  }
}

/** 步骤由服务端推进，客户端只负责跳转到对应页面。 */
watch(
  () => wizard.value?.step,
  (step) => {
    if (step === 'NAME') void router.push({ name: 'assistant-create-name' })
    else if (step === 'AVATAR') void router.push({ name: 'assistant-create-avatar' })
    else if (step === 'SUMMARY' || step === 'COMPLETED') void router.push({ name: 'assistant-create-summary' })
  },
)

onMounted(() => void start())
</script>

<template>
  <div class="wizard">
    <PageHeader title="创建我的dong虾" description="回答几个问题，AI 会帮你把它的岗位定位写清楚" />
    <WizardStepper :active="1" />

    <div class="wizard__body dc-scroll">
      <EndpointNotice method="POST" :endpoint="assistantEndpoints.wizardSessions" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!wizard" state="error" :message="loadError" @retry="start" />

      <template v-else>
        <ol class="wizard__turns">
          <li
            v-for="turn in wizard.turns"
            :key="turn.turnId"
            class="wizard__turn"
            :class="turn.role === 'USER' ? 'wizard__turn--user' : 'wizard__turn--wizard'"
          >
            <p class="wizard__turn-text">{{ turn.content }}</p>
          </li>
        </ol>

        <div
          v-if="wizard.turns.length > 0 && wizard.turns[wizard.turns.length - 1].suggestedReplies.length > 0"
          class="dc-row wizard__suggestions"
        >
          <button
            v-for="suggestion in wizard.turns[wizard.turns.length - 1].suggestedReplies"
            :key="suggestion"
            class="dc-chip dc-chip--button"
            type="button"
            :disabled="replying"
            @click="send(suggestion)"
          >
            {{ suggestion }}
          </button>
        </div>

        <section v-if="wizard.confirmedFields.length > 0" class="dc-card dc-card--flat wizard__confirmed">
          <p class="dc-section-label">已确认</p>
          <p v-for="field in wizard.confirmedFields" :key="field.key" class="dc-hint">
            {{ field.label }}：{{ field.value }}
          </p>
        </section>

        <p v-if="replyError" class="dc-hint dc-hint--danger">{{ replyError }}</p>
      </template>
    </div>

    <div v-if="wizard" class="wizard__composer">
      <textarea
        v-model="reply"
        class="dc-input wizard__input"
        rows="2"
        placeholder="用一两句话回答"
        @keydown.enter.exact.prevent="canReply && send(reply.trim())"
      />
      <button class="dc-button dc-button--primary" type="button" :disabled="!canReply" @click="send(reply.trim())">
        <span v-if="replying" class="dc-spinner" aria-hidden="true" />
        回答
      </button>
    </div>
  </div>
</template>

<style scoped>
.wizard {
  display: grid;
  min-height: 0;
  grid-template-rows: auto auto minmax(0, 1fr) auto;
}

.wizard__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.wizard__turns {
  display: grid;
  gap: var(--dc-space-3);
}

.wizard__turn {
  display: flex;
}

.wizard__turn--user {
  justify-content: flex-end;
}

.wizard__turn-text {
  max-width: min(620px, 80%);
  padding: var(--dc-space-3) var(--dc-space-4);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow-sm);
  line-height: var(--dc-leading-relaxed);
  white-space: pre-wrap;
}

.wizard__turn--user .wizard__turn-text {
  background: var(--dc-accent-weak);
}

.wizard__suggestions {
  flex-wrap: wrap;
}

.wizard__confirmed {
  display: grid;
  gap: var(--dc-space-1);
}

.wizard__composer {
  display: flex;
  align-items: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6) var(--dc-space-4);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}

.wizard__input {
  flex: 1;
  resize: vertical;
}
</style>
