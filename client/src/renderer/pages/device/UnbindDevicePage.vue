<script setup lang="ts">
/**
 * 解除 U 盘授权。解除后这块盘不能再登录，属于高风险操作，需要填原因并确认。
 * 目标接口 POST /api/client/v1/devices/binding/unbind
 */
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { deviceEndpoints } from '../../../api/endpoints'
import { unbindDevice } from '../../../api/modules/device'
import { useDeviceStore } from '../../../stores/device-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()
const device = useDeviceStore()

const reason = ref('')
const confirmed = ref(false)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

const bindingId = computed(() => device.binding?.bindingId ?? null)
const canSubmit = computed(
  () => bindingId.value !== null && reason.value.trim().length > 0 && confirmed.value && !submitting.value,
)

async function submit(): Promise<void> {
  const id = bindingId.value
  if (id === null) return
  submitting.value = true
  errorMessage.value = null
  try {
    await unbindDevice({ bindingId: id, reason: reason.value.trim() }, newIdempotencyKey())
    await device.loadBinding()
    void router.replace({ name: 'device-management' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="解除 U 盘授权" tone="danger" :width="470" @close="router.back()">
    <EndpointNotice method="POST" :endpoint="deviceEndpoints.unbind" />

    <p class="dc-hint dc-hint--danger">
      解除后这块盘不能再登录 dongclaw，需要重新授权才能继续用。盘上已有的成果文件保留。
    </p>

    <p v-if="bindingId === null" class="dc-hint dc-hint--danger">
      还没有读到当前授权信息，无法解除。请回到授权页重新加载。
    </p>

    <label class="dc-field">
      <span class="dc-label">解除原因</span>
      <textarea v-model="reason" class="dc-input" rows="3" placeholder="比如换设备、盘损坏" />
    </label>

    <label class="dc-check">
      <input v-model="confirmed" type="checkbox" />
      <span class="dc-hint">我确认解除这块盘的授权。</span>
    </label>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--danger" type="button" :disabled="!canSubmit" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        解除授权
      </button>
    </template>
  </ModalShell>
</template>
