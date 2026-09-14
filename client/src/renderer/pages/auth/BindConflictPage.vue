<script setup lang="ts">
/**
 * 绑定冲突。账号已在另一台 U 盘上有生效授权。
 *
 * 解决方式是冻结旧授权后重新绑定本机（POST /devices/binding，freezeExistingBinding=true）。
 * 这会让原 U 盘失去授权，属于不可逆操作，必须由用户显式勾选确认，并携带幂等键。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DeviceBindingConflict } from '../../../api/contract/device'
import { apiErrorMessage } from '../../../api/core/errors'
import { deviceEndpoints } from '../../../api/endpoints'
import { bindDevice, getBindingConflict } from '../../../api/modules/device'
import { useSessionStore } from '../../../stores/session-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import RequestState from '../../components/shared/RequestState.vue'
import GateLayout from '../../layouts/GateLayout.vue'
import { formatBytes, formatDateTime } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()
const session = useSessionStore()

const conflict = ref<DeviceBindingConflict | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)

const confirmed = ref(false)
const fingerprint = ref<string | null>(null)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const canRebind = computed(() => confirmed.value && fingerprint.value !== null && !submitting.value)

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
}

async function readFingerprint(): Promise<void> {
  const desktop = window.dongclawDesktop
  if (!desktop) return
  try {
    fingerprint.value = await desktop.readDeviceFingerprint()
  } catch {
    fingerprint.value = null
  }
}

async function freezeAndRebind(): Promise<void> {
  if (fingerprint.value === null) return
  submitting.value = true
  submitError.value = null
  try {
    const result = await bindDevice(
      { deviceFingerprint: fingerprint.value, freezeExistingBinding: true },
      newIdempotencyKey(),
    )
    if (result.status === 'ACTIVE') {
      if (session.profile) session.updateProfile({ ...session.profile, deviceBound: true })
      void router.replace({ name: 'workspace' })
      return
    }
    submitError.value = `绑定未生效，服务端返回状态 ${result.status}。`
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  void readFingerprint()
  void load()
})
</script>

<template>
  <GateLayout title="账号已在另一台 U 盘上授权" :width="560">
    <EndpointNotice method="GET" :endpoint="deviceEndpoints.conflict" />

    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!conflict" state="error" :message="loadError" compact @retry="load" />

    <template v-else>
      <div class="conflict__pair">
        <section class="dc-card dc-card--flat">
          <p class="dc-section-label">已授权的 U 盘</p>
          <p>{{ conflict.boundDevice.maskedSerialNumber }}</p>
          <p class="dc-hint">容量 {{ formatBytes(conflict.boundDevice.capacityBytes) }}</p>
          <p class="dc-hint">最后活跃 {{ formatDateTime(conflict.boundDeviceLastActiveAt) }}</p>
        </section>
        <section class="dc-card dc-card--flat">
          <p class="dc-section-label">当前插入的 U 盘</p>
          <p>{{ conflict.currentDevice.maskedSerialNumber }}</p>
          <p class="dc-hint">容量 {{ formatBytes(conflict.currentDevice.capacityBytes) }}</p>
          <p class="dc-hint">可用 {{ formatBytes(conflict.currentDevice.freeBytes) }}</p>
        </section>
      </div>

      <p class="dc-hint dc-hint--clay">
        换绑会冻结原 U 盘上的授权，原 U 盘将无法继续使用本账号。此操作不可撤销。
      </p>

      <label class="dc-check">
        <input v-model="confirmed" type="checkbox" />
        <span class="dc-hint">我确认冻结原 U 盘的授权，并把当前 U 盘设为授权设备。</span>
      </label>

      <p v-if="fingerprint === null" class="dc-hint dc-hint--clay">
        未能从客户端主进程读取设备标识，无法提交换绑。请在 Electron 客户端内打开。
      </p>
      <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>

      <button class="dc-button dc-button--primary dc-button--block" type="button" :disabled="!canRebind" @click="freezeAndRebind">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        冻结原授权并绑定本机
      </button>
      <button class="dc-button dc-button--text dc-button--block" type="button" @click="router.push({ name: 'bind-device' })">
        返回
      </button>
    </template>
  </GateLayout>
</template>

<style scoped>
.conflict__pair {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: 1fr 1fr;
}

.conflict__pair section {
  display: grid;
  align-content: start;
  gap: var(--dc-space-1);
}
</style>
