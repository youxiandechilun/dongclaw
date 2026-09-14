<script setup lang="ts">
/**
 * U 盘授权绑定。硬件指纹由 Electron 主进程通过 preload 提供，
 * 渲染进程不生成也不编造指纹；授权凭证由服务端签发，密钥不落客户端。
 * 目标接口 POST /api/client/v1/devices/binding
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DeviceBinding } from '../../../api/contract/device'
import { ClientApiError, apiErrorMessage } from '../../../api/core/errors'
import { deviceEndpoints } from '../../../api/endpoints'
import { bindDevice, getCurrentBinding } from '../../../api/modules/device'
import { useSessionStore } from '../../../stores/session-store'
import DevelopmentEntry from '../../components/shared/DevelopmentEntry.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import GateLayout from '../../layouts/GateLayout.vue'
import { formatBytes } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()
const session = useSessionStore()

const binding = ref<DeviceBinding | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const submitting = ref(false)
const submitError = ref<string | null>(null)

/** preload 未注入时为 null，此时按钮禁用并说明原因，不用假指纹提交。 */
const fingerprint = ref<string | null>(null)

const canBind = computed(() => fingerprint.value !== null && !submitting.value)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    binding.value = await getCurrentBinding()
    if (binding.value.status === 'CONFLICT') void router.replace({ name: 'bind-device-conflict' })
  } catch (error) {
    binding.value = null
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

async function submit(): Promise<void> {
  if (fingerprint.value === null) return
  submitting.value = true
  submitError.value = null
  try {
    const result = await bindDevice(
      { deviceFingerprint: fingerprint.value, freezeExistingBinding: false },
      newIdempotencyKey(),
    )
    binding.value = result
    if (result.status === 'CONFLICT') void router.replace({ name: 'bind-device-conflict' })
    else if (result.status === 'ACTIVE') {
      if (session.profile) session.updateProfile({ ...session.profile, deviceBound: true })
      void router.replace({ name: 'workspace' })
    }
  } catch (error) {
    /* 设备已被其它账号绑定时后端返回冲突业务码，跳转冲突页由用户决定。 */
    if (error instanceof ClientApiError && error.code?.includes('CONFLICT')) {
      void router.replace({ name: 'bind-device-conflict' })
      return
    }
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
  <GateLayout title="绑定授权 U 盘" subtitle="绑定后这台 U 盘将作为你的授权设备" :width="480">
    <EndpointNotice method="POST" :endpoint="deviceEndpoints.bind" />

    <p v-if="loading" class="dc-row"><span class="dc-spinner" aria-hidden="true" />正在读取绑定状态</p>
    <p v-else-if="loadError" class="dc-hint dc-hint--danger">{{ loadError }}</p>

    <div v-if="binding" class="dc-card dc-card--flat bind__device">
      <p class="dc-panel-title">当前 U 盘</p>
      <p class="dc-hint">序列号 {{ binding.device.maskedSerialNumber }}</p>
      <p class="dc-hint">
        容量 {{ formatBytes(binding.device.capacityBytes) }} · 可用 {{ formatBytes(binding.device.freeBytes) }}
      </p>
      <p class="dc-hint">状态 {{ binding.status }}</p>
    </div>

    <p v-if="fingerprint === null" class="dc-hint dc-hint--clay">
      未能从客户端主进程读取设备标识，无法提交绑定。请在 Electron 客户端内打开。
    </p>

    <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>

    <button class="dc-button dc-button--primary dc-button--block" type="button" :disabled="!canBind" @click="submit">
      <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
      绑定这台 U 盘
    </button>

    <template #footer>
      <DevelopmentEntry target-name="workspace" />
    </template>
  </GateLayout>
</template>

<style scoped>
.bind__device {
  display: grid;
  gap: var(--dc-space-1);
}
</style>
