<script setup lang="ts">
/**
 * 授权冲突处理（产品第 3 章）。
 *
 * 一个账号同时只有一块盘有效。用户选择冻结旧授权后才重新提交绑定，
 * 冻结是有后果的操作，必须显式确认，不默认执行。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DeviceBindingConflict } from '../../../api/contract/device'
import { apiErrorMessage } from '../../../api/core/errors'
import { deviceEndpoints } from '../../../api/endpoints'
import { bindDevice, getBindingConflict } from '../../../api/modules/device'
import { useDeviceStore } from '../../../stores/device-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()
const device = useDeviceStore()

const conflict = ref<DeviceBindingConflict | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const fingerprint = ref<string | null>(null)
const acknowledged = ref(false)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const canSubmit = computed(
  () => fingerprint.value !== null && acknowledged.value && !submitting.value,
)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    conflict.value = await getBindingConflict()
  } catch (error) {
    conflict.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
  /* 指纹由主进程读取真实硬件信息；读不到就禁用提交，不构造占位值。 */
  const desktop = window.dongclawDesktop
  if (desktop) {
    try {
      fingerprint.value = await desktop.readDeviceFingerprint()
    } catch {
      fingerprint.value = null
    }
  }
}

async function submit(): Promise<void> {
  if (fingerprint.value === null) return
  submitting.value = true
  submitError.value = null
  try {
    await bindDevice(
      { deviceFingerprint: fingerprint.value, freezeExistingBinding: true },
      newIdempotencyKey(),
    )
    await device.loadBinding()
    void router.replace({ name: 'device-management' })
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="conflict">
    <PageHeader title="授权冲突" description="一个账号同时只能有一块盘生效" />

    <div class="conflict__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="deviceEndpoints.conflict" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!conflict" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <div class="conflict__pair">
          <section class="dc-card conflict__card">
            <p class="dc-section-label">当前这块盘</p>
            <p class="dc-mono">{{ conflict.currentDevice.maskedSerialNumber }}</p>
            <p class="dc-hint">
              容量 {{ formatBytes(conflict.currentDevice.capacityBytes) }} · 剩余
              {{ formatBytes(conflict.currentDevice.freeBytes) }}
            </p>
          </section>

          <section class="dc-card conflict__card">
            <p class="dc-section-label">已授权的盘</p>
            <p class="dc-mono">{{ conflict.boundDevice.maskedSerialNumber }}</p>
            <p class="dc-hint">
              容量 {{ formatBytes(conflict.boundDevice.capacityBytes) }} · 剩余
              {{ formatBytes(conflict.boundDevice.freeBytes) }}
            </p>
            <p v-if="conflict.boundDeviceLastActiveAt" class="dc-hint">
              最近活跃 {{ formatDateTime(conflict.boundDeviceLastActiveAt) }}
            </p>
          </section>
        </div>

        <p class="dc-hint dc-hint--clay">
          把授权换到当前这块盘，旧盘会被冻结，之后不能再用它登录，直到重新授权。旧盘上已有的成果文件不受影响。
        </p>

        <p v-if="fingerprint === null" class="dc-hint dc-hint--danger">
          读不到这块盘的硬件标识，暂时不能切换授权。请确认 U 盘已插好后重试。
        </p>

        <label class="dc-check">
          <input v-model="acknowledged" type="checkbox" :disabled="fingerprint === null" />
          <span class="dc-hint">我确认冻结旧授权，把授权换到当前这块盘。</span>
        </label>

        <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>
      </template>
    </div>

    <footer class="conflict__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.back()">先不处理</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSubmit" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        换到这块盘
      </button>
    </footer>
  </div>
</template>

<style scoped>
.conflict {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.conflict__body {
  display: grid;
  max-width: 720px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.conflict__pair {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: 1fr 1fr;
}

.conflict__card {
  display: grid;
  gap: var(--dc-space-1);
  align-content: start;
}

.conflict__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
