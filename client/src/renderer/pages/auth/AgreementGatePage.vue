<script setup lang="ts">
/**
 * 协议确认。文档清单与版本来自接口，前端不写死版本号。
 * 目标接口 GET /api/client/v1/agreements/required、POST /agreements/acceptances
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { AgreementVersionSummary } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { agreementEndpoints } from '../../../api/endpoints'
import { acceptAgreements, getRequiredAgreements } from '../../../api/modules/agreement'
import { useSessionStore } from '../../../stores/session-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import RequestState from '../../components/shared/RequestState.vue'
import GateLayout from '../../layouts/GateLayout.vue'

const router = useRouter()
const session = useSessionStore()

const agreements = ref<readonly AgreementVersionSummary[]>([])
const checked = ref<readonly string[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const requiredKeys = computed(() => agreements.value.filter((item) => item.required).map((item) => item.documentKey))
const allRequiredChecked = computed(() => requiredKeys.value.every((key) => checked.value.includes(key)))

function toggle(documentKey: string): void {
  checked.value = checked.value.includes(documentKey)
    ? checked.value.filter((key) => key !== documentKey)
    : [...checked.value, documentKey]
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    agreements.value = await getRequiredAgreements()
  } catch (error) {
    agreements.value = []
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  if (!session.isAuthenticated) {
    void router.push({ name: 'login' })
    return
  }
  submitting.value = true
  submitError.value = null
  try {
    await acceptAgreements({
      acceptances: agreements.value
        .filter((item) => checked.value.includes(item.documentKey))
        .map((item) => ({ documentKey: item.documentKey, version: item.version })),
    })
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
  <GateLayout
    title="用户协议与隐私政策"
    :subtitle="session.isAuthenticated ? '需要确认后才能继续使用' : null"
    :width="640"
    body-height="clamp(420px, calc(100vh - 280px), 486px)"
    :show-compact-logo="false"
    reserve-footer-space
  >
    <section class="agreement-panel" aria-label="用户协议与隐私政策内容">
      <EndpointNotice method="GET" :endpoint="agreementEndpoints.requiredVersions" />

      <div class="agreement-panel__main">
        <RequestState v-if="loading" state="loading" compact />
        <RequestState v-else-if="loadError" state="error" :message="loadError" compact @retry="load" />
        <RequestState
          v-else-if="agreements.length === 0"
          state="empty"
          empty-title="当前没有已发布的协议"
          empty-description="服务端没有返回当前生效的用户协议或隐私政策。"
          compact
        />

        <div v-else class="agreement-panel__content">
          <ul class="agreements">
            <li v-for="item in agreements" :key="item.documentKey" class="agreements__row">
              <label v-if="session.isAuthenticated" class="dc-check">
                <input
                  type="checkbox"
                  :checked="checked.includes(item.documentKey)"
                  @change="toggle(item.documentKey)"
                />
                <span>
                  <span class="agreements__title">{{ item.title }}</span>
                  <span class="dc-hint">版本 {{ item.version }}{{ item.required ? ' · 必需' : '' }}</span>
                </span>
              </label>
              <span v-else class="agreements__summary">
                <span class="agreements__title">{{ item.title }}</span>
                <span class="dc-hint">版本 {{ item.version }} · 当前生效</span>
              </span>
              <button
                class="dc-button dc-button--text"
                type="button"
                @click="router.push({ name: 'legal-document', params: { documentKey: item.documentKey } })"
              >
                查看全文
              </button>
            </li>
          </ul>

          <p class="agreement-panel__message dc-hint dc-hint--danger">{{ submitError }}</p>

          <button
            v-if="session.isAuthenticated"
            class="dc-button dc-button--primary dc-button--block"
            type="button"
            :disabled="!allRequiredChecked || submitting"
            @click="submit"
          >
            <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
            同意并继续
          </button>
        </div>
      </div>

      <button
        v-if="!session.isAuthenticated"
        class="dc-button dc-button--outlined dc-button--block agreement-panel__back"
        type="button"
        @click="router.push({ name: 'login' })"
      >
        返回登录
      </button>
    </section>
  </GateLayout>
</template>

<style scoped>
.agreement-panel {
  display: grid;
  overflow: hidden;
  height: 100%;
  gap: var(--dc-space-4);
  padding: var(--dc-space-6);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.agreement-panel__main,
.agreement-panel__main :deep(.request-state) {
  width: 100%;
  min-height: 0;
}

.agreement-panel__main {
  display: grid;
}

.agreement-panel__main :deep(.request-state) {
  min-height: 100%;
  border: 0;
  background: transparent;
}

.agreement-panel__content {
  display: grid;
  height: 100%;
  min-height: 0;
  gap: var(--dc-space-4);
  grid-template-rows: minmax(0, 1fr) 18px auto;
}

.agreements {
  display: grid;
  min-height: 0;
  align-content: start;
  gap: var(--dc-space-3);
  padding-right: var(--dc-space-2);
  overflow-y: auto;
}

.agreements__row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--dc-space-3);
}

.agreements__row .dc-check span {
  display: grid;
  gap: 2px;
}

.agreements__summary {
  display: grid;
  gap: 2px;
}

.agreements__title {
  font-size: var(--dc-text-base);
}

.agreement-panel__message {
  min-height: 18px;
}

.agreement-panel__back {
  flex: none;
}
</style>
