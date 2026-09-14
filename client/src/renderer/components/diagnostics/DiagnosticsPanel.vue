<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { SelfCheckReport } from '../../../api/contract/boot'
import { apiErrorMessage } from '../../../api/core/errors'
import { bootEndpoints } from '../../../api/endpoints'
import { formatDateTime } from '../../utils/format'
import { collectSelfCheckReport } from '../../utils/self-check'
import EndpointNotice from '../shared/EndpointNotice.vue'
import RequestState from '../shared/RequestState.vue'

const props = withDefaults(
  defineProps<{
    readonly showBack?: boolean
    readonly contained?: boolean
  }>(),
  { showBack: false, contained: false },
)

const router = useRouter()
const report = ref<SelfCheckReport | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const copyHint = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  copyHint.value = null
  try {
    report.value = await collectSelfCheckReport()
  } catch (error) {
    report.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function copyDiagnostics(): Promise<void> {
  const text = report.value?.diagnosticText
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    copyHint.value = '诊断信息已复制。'
  } catch {
    copyHint.value = '复制失败，请手动选择文本。'
  }
}

onMounted(() => void load())
</script>

<template>
  <section
    class="diagnostics-panel"
    :class="{ 'diagnostics-panel--contained': props.contained }"
    aria-label="详细诊断结果"
  >
    <EndpointNotice method="POST" :endpoint="bootEndpoints.selfCheck" />

    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!report" state="error" :message="errorMessage" compact @retry="load" />

    <div v-else class="diagnostics-panel__content">
      <div class="diagnostics-panel__meta">
        <span class="dc-hint">检查时间 {{ formatDateTime(report.checkedAt) }}</span>
        <button class="dc-button dc-button--text" type="button" @click="load">重新诊断</button>
      </div>

      <div class="diagnostics-panel__scroll">
        <ul class="diagnostics">
          <li v-for="item in report.items" :key="item.key" class="diagnostics__row">
            <p class="diagnostics__label">
              <span>{{ item.label }}</span>
              <span
                class="dc-chip"
                :class="item.state === 'FAILED' ? 'dc-chip--danger' : item.state === 'WARNING' ? 'dc-chip--clay' : ''"
              >
                {{ item.state }}
              </span>
            </p>
            <p v-if="item.technicalDetail" class="dc-hint dc-mono">{{ item.technicalDetail }}</p>
            <ul v-if="item.suggestedActions.length > 0" class="diagnostics__actions">
              <li v-for="action in item.suggestedActions" :key="action" class="dc-hint">· {{ action }}</li>
            </ul>
          </li>
        </ul>

        <section v-if="report.capabilities.length > 0" class="dc-stack diagnostics-panel__capabilities">
          <h2 class="dc-section-label">可用能力</h2>
          <div class="dc-row diagnostics__caps">
            <span
              v-for="capability in report.capabilities"
              :key="capability.key"
              class="dc-chip"
              :class="capability.available ? 'dc-chip--accent' : ''"
            >
              {{ capability.label }}
            </span>
          </div>
        </section>
      </div>

      <div class="dc-row diagnostics-panel__actions">
        <button class="dc-button dc-button--outlined" type="button" @click="copyDiagnostics">复制诊断信息</button>
        <button v-if="props.showBack" class="dc-button dc-button--text" type="button" @click="router.back()">返回</button>
        <span v-if="copyHint" class="dc-hint">{{ copyHint }}</span>
      </div>
    </div>
  </section>
</template>

<style scoped>
.diagnostics-panel {
  display: grid;
  min-height: 0;
  align-content: start;
  gap: var(--dc-space-4);
}

.diagnostics-panel--contained {
  overflow: hidden;
  height: 100%;
  padding: var(--dc-space-6);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  align-content: stretch;
}

.diagnostics-panel__content {
  display: grid;
  min-height: 0;
  gap: var(--dc-space-4);
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.diagnostics-panel__scroll {
  display: grid;
  min-height: 0;
  align-content: start;
  gap: var(--dc-space-4);
}

.diagnostics-panel--contained .diagnostics-panel__scroll {
  padding-right: var(--dc-space-2);
  overflow-y: auto;
}

.diagnostics-panel--contained :deep(.request-state) {
  width: 100%;
  min-height: 100%;
  border: 0;
  background: transparent;
}

.diagnostics-panel__meta {
  display: flex;
  min-height: 32px;
  align-items: center;
  justify-content: space-between;
  gap: var(--dc-space-3);
}

.diagnostics {
  display: grid;
  gap: var(--dc-space-3);
}

.diagnostics__row {
  display: grid;
  gap: var(--dc-space-1);
  padding-bottom: var(--dc-space-3);
  border-bottom: 1px solid var(--dc-border);
}

.diagnostics__label {
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
  font-weight: 600;
}

.diagnostics__actions {
  display: grid;
  gap: 2px;
}

.diagnostics__caps,
.diagnostics-panel__actions {
  flex-wrap: wrap;
}

.diagnostics-panel__capabilities {
  padding-bottom: var(--dc-space-1);
}
</style>
