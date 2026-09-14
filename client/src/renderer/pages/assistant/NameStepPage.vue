<script setup lang="ts">
/**
 * 取名步骤。命名规则（dong 前缀、长度、不与官方或已有重名、内容合规）
 * 全部由服务端校验并返回逐条结果，客户端不本地实现规则判断。
 * 目标接口 POST /api/client/v1/assistants/custom/name-check
 */
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { CircleCheck, CircleClose } from '@element-plus/icons-vue'
import type { AssistantNameCheckResult } from '../../../api/contract/assistant'
import { apiErrorMessage } from '../../../api/core/errors'
import { assistantEndpoints } from '../../../api/endpoints'
import { checkAssistantName } from '../../../api/modules/assistant'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import WizardStepper from '../../components/shared/WizardStepper.vue'

const router = useRouter()
const assistants = useAssistantStore()

const name = ref(assistants.wizardDraftName ?? '')
const result = ref<AssistantNameCheckResult | null>(null)
const checking = ref(false)
const errorMessage = ref<string | null>(null)

const canContinue = computed(() => result.value?.valid === true)

let debounce: ReturnType<typeof setTimeout> | null = null
watch(name, (next) => {
  if (debounce !== null) clearTimeout(debounce)
  result.value = null
  const trimmed = next.trim()
  if (trimmed.length === 0) return
  debounce = setTimeout(() => void check(trimmed), 300)
})

async function check(value: string): Promise<void> {
  checking.value = true
  errorMessage.value = null
  try {
    result.value = await checkAssistantName({ name: value })
  } catch (error) {
    result.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    checking.value = false
  }
}

function next(): void {
  assistants.setWizardDraftName(name.value.trim())
  void router.push({ name: 'assistant-create-avatar' })
}
</script>

<template>
  <div class="name-step">
    <PageHeader title="给它取个名字" description="命名规则由服务端校验" />
    <WizardStepper :active="2" />

    <div class="name-step__body dc-scroll">
      <EndpointNotice method="POST" :endpoint="assistantEndpoints.nameCheck" />

      <label class="dc-field name-step__field">
        <span class="dc-label">名称</span>
        <input v-model="name" class="dc-input" type="text" placeholder="例如 dong小蓝" maxlength="20" />
      </label>

      <p v-if="checking" class="dc-row dc-hint"><span class="dc-spinner" aria-hidden="true" />正在校验</p>
      <p v-else-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

      <ul v-else-if="result" class="name-step__rules">
        <li v-for="rule in result.rules" :key="rule.key" class="dc-row name-step__rule">
          <span class="name-step__glyph" :class="rule.passed ? 'name-step__glyph--ok' : 'name-step__glyph--bad'">
            <component :is="rule.passed ? CircleCheck : CircleClose" aria-hidden="true" />
          </span>
          <span>
            <span>{{ rule.label }}</span>
            <span v-if="rule.message" class="dc-hint">{{ rule.message }}</span>
          </span>
        </li>
      </ul>

      <p v-else class="dc-hint">输入名称后会实时校验。</p>
    </div>

    <footer class="name-step__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'assistant-create' })">
        返回向导
      </button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canContinue" @click="next">
        下一步
      </button>
    </footer>
  </div>
</template>

<style scoped>
.name-step {
  display: grid;
  min-height: 0;
  grid-template-rows: auto auto minmax(0, 1fr) auto;
}

.name-step__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.name-step__field {
  max-width: 360px;
}

.name-step__rules {
  display: grid;
  gap: var(--dc-space-2);
}

.name-step__rule {
  align-items: flex-start;
}

.name-step__rule span span {
  display: block;
}

.name-step__glyph {
  display: inline-flex;
  width: 16px;
  flex: none;
}

.name-step__glyph svg {
  width: 16px;
  height: 16px;
}

.name-step__glyph--ok {
  color: var(--dc-accent);
}

.name-step__glyph--bad {
  color: var(--dc-danger);
}

.name-step__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
