<script setup lang="ts">
/**
 * 充值。套餐、价格、支付渠道全部由服务端配置下发，客户端不写死任何套餐。
 * 目标接口 GET /api/client/v1/points/recharge-catalog、POST /points/orders
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { RechargeCatalog } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import { pointsEndpoints } from '../../../api/endpoints'
import { createRechargeOrder, getRechargeCatalog } from '../../../api/modules/points'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatInteger, formatMoneyFen } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()

const catalog = ref<RechargeCatalog | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)

const packageId = ref<string | null>(null)
const channelId = ref<string | null>(null)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const canSubmit = computed(() => packageId.value !== null && channelId.value !== null && !submitting.value)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    catalog.value = await getRechargeCatalog()
    /* 默认选中服务端标记的推荐套餐与第一个可用渠道，不硬编码任何 id。 */
    packageId.value = catalog.value.packages.find((item) => item.recommended)?.packageId ?? null
    channelId.value = catalog.value.channels.find((item) => item.available)?.channelId ?? null
  } catch (error) {
    catalog.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  if (packageId.value === null || channelId.value === null) return
  submitting.value = true
  submitError.value = null
  try {
    const order = await createRechargeOrder(
      { packageId: packageId.value, channelId: channelId.value },
      newIdempotencyKey(),
    )
    void router.push({ name: 'points-payment', params: { orderId: order.orderId } })
  } catch (error) {
    submitError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="recharge">
    <PageHeader title="充值积分" description="套餐与价格由服务端下发" />

    <div class="recharge__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="pointsEndpoints.rechargeCatalog" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!catalog" state="error" :message="loadError" @retry="load" />
      <RequestState
        v-else-if="catalog.packages.length === 0"
        state="empty"
        empty-title="暂无可选套餐"
        empty-description="接口未返回充值套餐。"
      />

      <template v-else>
        <section class="dc-stack">
          <h2 class="dc-section-label">选择套餐</h2>
          <ul class="recharge__packages">
            <li v-for="item in catalog.packages" :key="item.packageId">
              <button
                class="recharge__package"
                :class="{ 'recharge__package--active': packageId === item.packageId }"
                type="button"
                @click="packageId = item.packageId"
              >
                <span v-if="item.recommended" class="dc-chip dc-chip--accent recharge__badge">推荐</span>
                <span class="recharge__points">{{ formatInteger(item.points) }}</span>
                <span v-if="Number(item.bonusPoints) > 0" class="dc-hint">
                  额外赠送 {{ formatInteger(item.bonusPoints) }}
                </span>
                <span class="recharge__price">{{ formatMoneyFen(item.priceFen) }}</span>
                <span class="dc-hint">{{ item.title }}</span>
              </button>
            </li>
          </ul>
        </section>

        <section class="dc-stack">
          <h2 class="dc-section-label">支付方式</h2>
          <div class="dc-row recharge__channels">
            <button
              v-for="channel in catalog.channels"
              :key="channel.channelId"
              class="dc-chip dc-chip--button"
              :class="{ 'dc-chip--accent': channelId === channel.channelId }"
              type="button"
              :disabled="!channel.available"
              :title="channel.unavailableReason ?? undefined"
              @click="channelId = channel.channelId"
            >
              {{ channel.label }}
              <template v-if="!channel.available && channel.unavailableReason">
                （{{ channel.unavailableReason }}）
              </template>
            </button>
          </div>
        </section>

        <p v-if="catalog.refundPolicyUrl" class="dc-hint">
          充值前请阅读
          <a class="dc-link" :href="catalog.refundPolicyUrl" target="_blank" rel="noreferrer">退款政策</a>。
        </p>
        <p v-if="submitError" class="dc-hint dc-hint--danger">{{ submitError }}</p>
      </template>
    </div>

    <footer class="recharge__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.back()">返回</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSubmit" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        去支付
      </button>
    </footer>
  </div>
</template>

<style scoped>
.recharge {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.recharge__body {
  display: grid;
  max-width: 760px;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.recharge__packages {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
}

.recharge__package {
  position: relative;
  display: grid;
  width: 100%;
  gap: 2px;
  padding: var(--dc-space-4);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  cursor: pointer;
  text-align: left;
}

.recharge__package--active {
  border-color: var(--dc-accent);
  background: var(--dc-accent-weak);
}

.recharge__badge {
  position: absolute;
  top: var(--dc-space-2);
  right: var(--dc-space-2);
}

.recharge__points {
  font-size: var(--dc-text-xl);
  font-weight: 600;
}

.recharge__price {
  margin-top: var(--dc-space-1);
  font-weight: 600;
}

.recharge__channels {
  flex-wrap: wrap;
}

.recharge__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
