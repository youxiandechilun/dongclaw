<script setup lang="ts">
/**
 * 法律文档阅读页。正文由服务端下发 HTML，客户端不内置协议文本。
 *
 * bodyHtml 来自服务端，渲染前先剥掉脚本与事件属性，避免文档内容执行代码。
 * 目标接口 GET /api/client/v1/agreements/{documentKey}
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { LegalDocument } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { agreementEndpoints } from '../../../api/endpoints'
import { getAgreementDocument } from '../../../api/modules/agreement'
import { useSessionStore } from '../../../stores/session-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import RequestState from '../../components/shared/RequestState.vue'
import GateLayout from '../../layouts/GateLayout.vue'
import { sanitizeDocumentHtml } from '../../utils/sanitize-html'
import { formatDateTime } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const documentKey = computed(() => String(route.params.documentKey))
const document = ref<LegalDocument | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

const safeHtml = computed(() =>
  document.value ? sanitizeDocumentHtml(document.value.bodyHtml) : '',
)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    document.value = await getAgreementDocument(documentKey.value)
  } catch (error) {
    document.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function leaveDocument(): void {
  if (!session.isAuthenticated) {
    void router.push({ name: 'login' })
    return
  }
  router.back()
}

watch(documentKey, () => void load())
onMounted(() => void load())
</script>

<template>
  <GateLayout
    :title="document?.title ?? '用户协议与隐私政策'"
    :subtitle="document ? `版本 ${document.version}` : null"
    :width="640"
    body-height="clamp(420px, calc(100vh - 280px), 486px)"
    :show-compact-logo="false"
    reserve-footer-space
  >
    <section class="legal__panel" aria-label="协议全文">
      <EndpointNotice method="GET" :endpoint="agreementEndpoints.document(documentKey)" />

      <div class="legal__main">
        <RequestState v-if="loading" state="loading" compact />
        <RequestState v-else-if="!document" state="error" :message="errorMessage" compact @retry="load" />

        <div v-else class="legal__document">
          <p class="dc-hint">生效日期 {{ formatDateTime(document.effectiveAt) }}</p>
          <!-- eslint-disable-next-line vue/no-v-html -->
          <article class="legal__content" v-html="safeHtml" />
        </div>
      </div>

      <button class="dc-button dc-button--outlined dc-button--block" type="button" @click="leaveDocument">
        {{ session.isAuthenticated ? '返回' : '返回登录' }}
      </button>
    </section>
  </GateLayout>
</template>

<style scoped>
.legal__panel {
  display: grid;
  overflow: hidden;
  height: 100%;
  min-height: 0;
  gap: var(--dc-space-4);
  padding: var(--dc-space-6);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.legal__main,
.legal__main :deep(.request-state) {
  width: 100%;
  min-height: 0;
}

.legal__main {
  display: grid;
}

.legal__main :deep(.request-state) {
  min-height: 100%;
  border: 0;
  background: transparent;
}

.legal__document {
  display: grid;
  min-height: 0;
  align-content: start;
  gap: var(--dc-space-3);
  padding-right: var(--dc-space-2);
  overflow-y: auto;
}

.legal__content {
  line-height: 1.7;
}

.legal__content :deep(h1),
.legal__content :deep(h2),
.legal__content :deep(h3) {
  margin: var(--dc-space-4) 0 var(--dc-space-2);
  font-size: var(--dc-text-md);
  font-weight: 600;
}

.legal__content :deep(p) {
  margin-bottom: var(--dc-space-2);
}

.legal__content :deep(ul),
.legal__content :deep(ol) {
  margin: 0 0 var(--dc-space-2) var(--dc-space-5);
}

.legal__content :deep(a) {
  color: var(--dc-accent);
}
</style>
