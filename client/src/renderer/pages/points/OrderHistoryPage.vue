<script setup lang="ts">
/**
 * 充值订单历史。状态与发票标记由服务端给出。
 * 目标接口 GET /api/client/v1/points/orders
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { PageResult } from '../../../api/contract/common'
import type { RechargeOrder, RechargeOrderStatus } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import { pointsEndpoints } from '../../../api/endpoints'
import { getRechargeOrders } from '../../../api/modules/points'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime, formatInteger, formatMoneyFen } from '../../utils/format'

const router = useRouter()

const PAGE_SIZE = 20

const page = ref<PageResult<RechargeOrder> | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const pageNo = ref(1)

const statusText: Readonly<Record<RechargeOrderStatus, string>> = {
  PENDING: '待支付',
  PAYING: '支付中',
  PAID: '已付款，待到账',
  CREDITED: '已到账',
  PAYMENT_FAILED: '支付失败',
  CLOSED: '已关闭',
  REFUNDING: '退款中',
  REFUNDED: '已退款',
  CALLBACK_ERROR: '结果确认中',
}

const totalPages = computed(() => page.value?.totalPages ?? 1)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    page.value = await getRechargeOrders(pageNo.value, PAGE_SIZE)
  } catch (error) {
    page.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

watch(pageNo, () => void load())
onMounted(() => void load())
</script>

<template>
  <div class="orders">
    <PageHeader title="充值订单" description="发票在订单到账后申请">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'points-overview' })">
          返回
        </button>
      </template>
    </PageHeader>

    <div class="orders__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="pointsEndpoints.orders" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!page" state="error" :message="errorMessage" @retry="load" />
      <RequestState
        v-else-if="page.items.length === 0"
        state="empty"
        empty-title="还没有充值订单"
        empty-description="充值后订单会出现在这里。"
      />

      <template v-else>
        <ul class="orders__list">
          <li v-for="order in page.items" :key="order.orderId" class="orders__row">
            <span class="orders__meta">
              <span class="dc-mono">{{ order.orderNumber }}</span>
              <span class="dc-hint">
                {{ formatDateTime(order.createdAt) }} · {{ order.channelLabel }} ·
                {{ formatInteger(order.points) }} 积分
                <template v-if="Number(order.bonusPoints) > 0">
                  （含赠送 {{ formatInteger(order.bonusPoints) }}）
                </template>
              </span>
            </span>

            <span class="orders__amount dc-mono">{{ formatMoneyFen(order.amountFen) }}</span>
            <span
              class="dc-chip orders__status"
              :class="order.status === 'CREDITED' ? 'dc-chip--accent' : order.status === 'PAYMENT_FAILED' ? 'dc-chip--clay' : ''"
            >
              {{ statusText[order.status] ?? order.status }}
            </span>

            <button
              v-if="order.status === 'PENDING' || order.status === 'PAYING'"
              class="dc-button dc-button--text"
              type="button"
              @click="router.push({ name: 'points-payment', params: { orderId: order.orderId } })"
            >
              继续支付
            </button>
            <button
              v-else-if="order.status === 'CREDITED' && !order.invoiceIssued"
              class="dc-button dc-button--text"
              type="button"
              @click="router.push({ name: 'points-invoice', params: { orderId: order.orderId } })"
            >
              申请发票
            </button>
            <span v-else-if="order.invoiceIssued" class="dc-hint orders__invoiced">已开票</span>
          </li>
        </ul>

        <div v-if="totalPages > 1" class="dc-row orders__pager">
          <button class="dc-button dc-button--text" type="button" :disabled="pageNo <= 1" @click="pageNo -= 1">
            上一页
          </button>
          <span class="dc-hint">{{ pageNo }} / {{ totalPages }}</span>
          <button
            class="dc-button dc-button--text"
            type="button"
            :disabled="pageNo >= totalPages"
            @click="pageNo += 1"
          >
            下一页
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.orders {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.orders__body {
  display: grid;
  max-width: 900px;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.orders__list {
  display: grid;
  gap: var(--dc-space-1);
}

.orders__row {
  display: flex;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3);
  border-bottom: 1px solid var(--dc-border);
}

.orders__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}

.orders__amount {
  flex: none;
  font-weight: 600;
}

.orders__status,
.orders__invoiced {
  flex: none;
}

.orders__pager {
  justify-content: center;
}
</style>
