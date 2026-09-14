<script setup lang="ts">
/**
 * 支付二维码与结果等待（产品第 9 章）。
 *
 * 二维码由服务端生成，客户端不构造支付串。到账结果只认服务端状态，
 * 绝不本地假设支付成功。二维码过期后需要重新创建支付意图。
 */
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { PaymentIntent, PaymentSettlement, RechargeOrderStatus } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { pointsEndpoints } from '../../../api/endpoints'
import { closeOrder, getPaymentIntent, getPaymentStatus } from '../../../api/modules/points'
import { usePointsStore } from '../../../stores/points-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import QrCodeFrame from '../../components/shared/QrCodeFrame.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatInteger, formatMoneyFen } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const points = usePointsStore()

const orderId = computed(() => String(route.params.orderId))
const intent = ref<PaymentIntent | null>(null)
const status = ref<RechargeOrderStatus | null>(null)
const settlement = ref<PaymentSettlement | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const actionError = ref<string | null>(null)
const expired = ref(false)
let subscription: LiveSubscription | null = null
let expiryTimer: ReturnType<typeof setTimeout> | null = null

/** 到账、失败、关闭都是终态，界面据此停止等待。 */
const TERMINAL: readonly RechargeOrderStatus[] = [
  'CREDITED',
  'PAYMENT_FAILED',
  'CLOSED',
  'REFUNDED',
  'CALLBACK_ERROR',
]

const succeeded = computed(() => status.value === 'CREDITED')
const failed = computed(
  () => status.value !== null && status.value !== 'CREDITED' && TERMINAL.includes(status.value),
)

function stopAll(): void {
  subscription?.stop()
  subscription = null
  if (expiryTimer !== null) clearTimeout(expiryTimer)
  expiryTimer = null
}

function scheduleExpiry(expiresAt: string): void {
  const remaining = new Date(expiresAt).getTime() - Date.now()
  if (!Number.isFinite(remaining)) return
  expiryTimer = setTimeout(
    () => {
      /* 过期后停止轮询，让用户重新生成二维码，而不是继续等一个死码。 */
      if (status.value === null || !TERMINAL.includes(status.value)) {
        expired.value = true
        subscription?.stop()
        subscription = null
      }
    },
    Math.max(0, remaining),
  )
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  expired.value = false
  stopAll()
  try {
    intent.value = await getPaymentIntent(orderId.value)
    scheduleExpiry(intent.value.expiresAt)
    subscription = subscribeLive<RechargeOrderStatus, PaymentSettlement>({
      pollOnce: (signal) => getPaymentStatus(orderId.value, signal),
      isTerminal: (next) => TERMINAL.includes(next),
      onUpdate: (result) => {
        status.value = result.state
        if (result.payload) settlement.value = result.payload
      },
      onComplete: (result) => {
        if (result.state === 'CREDITED') void points.loadBalance()
      },
      onError: (error) => {
        actionError.value = error.message
      },
    })
  } catch (error) {
    intent.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function abandon(): Promise<void> {
  actionError.value = null
  try {
    await closeOrder(orderId.value)
    stopAll()
    void router.replace({ name: 'points-overview' })
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  }
}

onMounted(() => void load())
onUnmounted(stopAll)
</script>

<template>
  <div class="payment">
    <PageHeader title="扫码支付" :description="intent ? `订单 ${intent.orderNumber}` : null" />

    <div class="payment__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="pointsEndpoints.orderPaymentIntent(orderId)" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!intent" state="error" :message="loadError" @retry="load" />

      <template v-else-if="succeeded">
        <section class="payment__result">
          <p class="payment__result-title">充值成功</p>
          <p v-if="settlement" class="dc-hint">
            到账 {{ formatInteger(settlement.creditedPoints) }} 积分，当前余额
            {{ formatInteger(settlement.balanceAfter) }}
          </p>
          <div class="dc-row">
            <button
              class="dc-button dc-button--outlined"
              type="button"
              @click="router.push({ name: 'points-invoice', params: { orderId } })"
            >
              申请发票
            </button>
            <button
              class="dc-button dc-button--primary"
              type="button"
              @click="router.replace({ name: 'points-overview' })"
            >
              完成
            </button>
          </div>
        </section>
      </template>

      <template v-else-if="failed">
        <section class="payment__result">
          <p class="payment__result-title">支付未完成</p>
          <p class="dc-hint dc-hint--danger">
            {{ settlement?.failureReason ?? `订单状态：${status}` }}
          </p>
          <p v-if="status === 'CALLBACK_ERROR'" class="dc-hint dc-hint--clay">
            支付结果确认中。如果已经付款，积分会在确认后自动到账，请稍后在订单里查看。
          </p>
          <div class="dc-row">
            <button class="dc-button dc-button--outlined" type="button" @click="load">重新支付</button>
            <button
              class="dc-button dc-button--text"
              type="button"
              @click="router.replace({ name: 'points-orders' })"
            >
              查看订单
            </button>
          </div>
        </section>
      </template>

      <template v-else>
        <p class="payment__amount">{{ formatMoneyFen(intent.amountFen) }}</p>
        <p class="dc-hint">使用 {{ intent.channelLabel }} 扫码</p>

        <QrCodeFrame
          :image-url="expired ? null : intent.qrCodeImageUrl"
          :state-text="expired ? '二维码已过期，请刷新后重新扫码' : '等待扫码'"
          :busy="!expired"
          :size="220"
          @refresh="load"
        />

        <p v-if="!expired" class="dc-row dc-hint">
          <span class="dc-spinner" aria-hidden="true" />
          正在等待支付结果，请不要关闭这个页面
        </p>

        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>

        <button class="dc-button dc-button--text" type="button" @click="abandon">放弃这笔充值</button>
      </template>
    </div>
  </div>
</template>

<style scoped>
.payment {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.payment__body {
  display: grid;
  justify-items: center;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-6);
  text-align: center;
}

.payment__amount {
  font-size: var(--dc-text-2xl);
  font-weight: 600;
}

.payment__result {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-8) var(--dc-space-4);
}

.payment__result-title {
  font-size: var(--dc-text-lg);
  font-weight: 600;
}
</style>
