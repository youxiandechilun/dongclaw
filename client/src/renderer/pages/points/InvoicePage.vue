<script setup lang="ts">
/**
 * 申请发票。企业发票需要税号，个人发票不需要。
 * 目标接口 POST /api/client/v1/points/invoice-requests
 */
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { InvoiceRecord, InvoiceType } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import { pointsEndpoints } from '../../../api/endpoints'
import { requestInvoice } from '../../../api/modules/points'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()

const orderId = computed(() => String(route.params.orderId))
const invoiceType = ref<InvoiceType>('PERSONAL')
const title = ref('')
const taxNumber = ref('')
const email = ref('')
const submitting = ref(false)
const errorMessage = ref<string | null>(null)
const record = ref<InvoiceRecord | null>(null)

const canSubmit = computed(() => {
  if (submitting.value) return false
  if (title.value.trim() === '' || email.value.trim() === '') return false
  if (invoiceType.value === 'ENTERPRISE' && taxNumber.value.trim() === '') return false
  return true
})

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    record.value = await requestInvoice(
      {
        orderId: orderId.value,
        invoiceType: invoiceType.value,
        title: title.value.trim(),
        taxNumber: invoiceType.value === 'ENTERPRISE' ? taxNumber.value.trim() : null,
        email: email.value.trim(),
      },
      newIdempotencyKey(),
    )
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="申请发票" :width="470" @close="router.back()">
    <EndpointNotice method="POST" :endpoint="pointsEndpoints.invoiceRequests" />

    <template v-if="record">
      <p>申请已提交。</p>
      <p class="dc-hint">
        订单 {{ record.orderNumber }} · 状态
        {{ record.status === 'PENDING' ? '开票中' : record.status === 'ISSUED' ? '已开票' : record.status }}
      </p>
      <p v-if="record.invoiceNumber" class="dc-hint dc-mono">发票号 {{ record.invoiceNumber }}</p>
      <p class="dc-hint">开好后会发到你填的邮箱。</p>
    </template>

    <template v-else>
      <div class="dc-row invoice__types">
        <button
          class="dc-chip dc-chip--button"
          :class="{ 'dc-chip--accent': invoiceType === 'PERSONAL' }"
          type="button"
          @click="invoiceType = 'PERSONAL'"
        >
          个人
        </button>
        <button
          class="dc-chip dc-chip--button"
          :class="{ 'dc-chip--accent': invoiceType === 'ENTERPRISE' }"
          type="button"
          @click="invoiceType = 'ENTERPRISE'"
        >
          企业
        </button>
      </div>

      <label class="dc-field">
        <span class="dc-label">{{ invoiceType === 'ENTERPRISE' ? '单位名称' : '姓名' }}</span>
        <input v-model="title" class="dc-input" type="text" />
      </label>

      <label v-if="invoiceType === 'ENTERPRISE'" class="dc-field">
        <span class="dc-label">纳税人识别号</span>
        <input v-model="taxNumber" class="dc-input" type="text" />
      </label>

      <label class="dc-field">
        <span class="dc-label">接收邮箱</span>
        <input v-model="email" class="dc-input" type="email" inputmode="email" />
      </label>

      <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
    </template>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">
        {{ record ? '关闭' : '取消' }}
      </button>
      <button
        v-if="!record"
        class="dc-button dc-button--primary"
        type="button"
        :disabled="!canSubmit"
        @click="submit"
      >
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        提交
      </button>
    </template>
  </ModalShell>
</template>

<style scoped>
.invoice__types {
  margin-bottom: var(--dc-space-3);
}
</style>
