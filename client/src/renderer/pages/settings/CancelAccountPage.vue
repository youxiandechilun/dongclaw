<script setup lang="ts">
/**
 * 申请注销账号。高风险不可逆操作：需要填写原因并勾选确认。
 * 目标接口 POST /api/client/v1/settings/cancellation-requests
 */
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { settingsEndpoints } from '../../../api/endpoints'
import { requestAccountCancellation } from '../../../api/modules/settings'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()

const reason = ref('')
const confirmed = ref(false)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)
const submitted = ref(false)

const canSubmit = computed(() => reason.value.trim().length > 0 && confirmed.value && !submitting.value)

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await requestAccountCancellation(reason.value.trim(), newIdempotencyKey())
    submitted.value = true
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="申请注销账号" tone="danger" :width="480" @close="router.back()">
    <EndpointNotice method="POST" :endpoint="settingsEndpoints.requestCancellation" />

    <template v-if="submitted">
      <p>注销申请已提交。</p>
      <p class="dc-hint">审核期间你仍然可以正常使用，处理结果会通知你。</p>
    </template>

    <template v-else>
      <p class="dc-hint dc-hint--danger">
        注销后账号、U 盘授权、积分余额与全部会话记录都会失效，且无法恢复。已产出的成果文件仍留在 U 盘上。
      </p>

      <label class="dc-field">
        <span class="dc-label">注销原因</span>
        <textarea v-model="reason" class="dc-input" rows="4" placeholder="说明一下原因，方便我们改进" />
      </label>

      <label class="dc-check">
        <input v-model="confirmed" type="checkbox" />
        <span class="dc-hint">我了解注销不可恢复，并确认继续。</span>
      </label>

      <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
    </template>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">
        {{ submitted ? '关闭' : '取消' }}
      </button>
      <button
        v-if="!submitted"
        class="dc-button dc-button--danger"
        type="button"
        :disabled="!canSubmit"
        @click="submit"
      >
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        提交申请
      </button>
    </template>
  </ModalShell>
</template>
