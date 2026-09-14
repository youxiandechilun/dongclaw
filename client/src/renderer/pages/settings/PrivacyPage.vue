<script setup lang="ts">
/**
 * 隐私与数据（产品第 12 章）。
 *
 * 数据边界说明、法律文档链接、可用能力开关全部由服务端下发，
 * 客户端不自行声明"哪些数据不上传"这类承诺。
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { PrivacyOptions } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { settingsEndpoints } from '../../../api/endpoints'
import { getPrivacyOptions, requestPersonalDataExport } from '../../../api/modules/settings'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()

const options = ref<PrivacyOptions | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const exporting = ref(false)
const exportHint = ref<string | null>(null)
const actionError = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    options.value = await getPrivacyOptions()
  } catch (error) {
    options.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function requestExport(): Promise<void> {
  exporting.value = true
  actionError.value = null
  exportHint.value = null
  try {
    await requestPersonalDataExport(newIdempotencyKey())
    exportHint.value = '导出申请已提交，处理完成后会通知你。'
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    exporting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="privacy">
    <PageHeader title="隐私与数据" description="你的数据存在哪、能带走什么" />

    <div class="privacy__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="settingsEndpoints.privacy" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!options" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <section v-for="note in options.boundaryNotes" :key="note.title" class="dc-card privacy__card">
          <p class="dc-section-label">{{ note.title }}</p>
          <p v-for="line in note.lines" :key="line" class="dc-hint">· {{ line }}</p>
        </section>

        <section v-if="options.documents.length > 0" class="dc-card privacy__card">
          <p class="dc-section-label">协议与政策</p>
          <p v-for="document in options.documents" :key="document.key">
            <a class="dc-link" :href="document.url" target="_blank" rel="noreferrer">{{ document.label }}</a>
          </p>
        </section>

        <section class="dc-card privacy__card">
          <p class="dc-section-label">导出个人数据</p>
          <p class="dc-hint">
            {{
              options.personalDataExportAvailable
                ? '导出会打包你的账号信息、会话记录与积分流水。'
                : '当前不支持导出个人数据。'
            }}
          </p>
          <button
            class="dc-button dc-button--outlined"
            type="button"
            :disabled="!options.personalDataExportAvailable || exporting"
            @click="requestExport"
          >
            <span v-if="exporting" class="dc-spinner" aria-hidden="true" />
            申请导出
          </button>
          <p v-if="exportHint" class="dc-hint">{{ exportHint }}</p>
        </section>

        <section class="dc-card privacy__card">
          <p class="dc-section-label">注销账号</p>
          <p v-if="options.accountCancellationAvailable" class="dc-hint">
            注销后账号与授权都会失效，U 盘上已有的成果文件保留在本地。
          </p>
          <p v-else class="dc-hint dc-hint--clay">
            {{ options.cancellationBlockedReason ?? '当前不能注销账号。' }}
          </p>
          <button
            class="dc-button dc-button--text privacy__danger"
            type="button"
            :disabled="!options.accountCancellationAvailable"
            @click="router.push({ name: 'settings-cancel-account' })"
          >
            申请注销
          </button>
        </section>

        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.privacy {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.privacy__body {
  display: grid;
  max-width: 640px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.privacy__card {
  display: grid;
  gap: var(--dc-space-2);
  justify-items: start;
}

.privacy__danger {
  color: var(--dc-danger);
}
</style>
