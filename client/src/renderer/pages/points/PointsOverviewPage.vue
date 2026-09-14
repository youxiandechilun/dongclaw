<script setup lang="ts">
/**
 * 积分总览（产品第 9 章）。余额构成与本月统计全部来自服务端。
 * 目标接口 GET /api/client/v1/points/overview
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { PointsOverview } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import { pointsEndpoints } from '../../../api/endpoints'
import { getPointsOverview } from '../../../api/modules/points'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatInteger } from '../../utils/format'

const router = useRouter()

const overview = ref<PointsOverview | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    overview.value = await getPointsOverview()
  } catch (error) {
    overview.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="points">
    <PageHeader title="积分" description="用于支付 AI 任务的消耗">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'points-flows' })">
          明细
        </button>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'points-orders' })">
          订单
        </button>
        <button class="dc-button dc-button--primary" type="button" @click="router.push({ name: 'points-recharge' })">
          充值
        </button>
      </template>
    </PageHeader>

    <div class="points__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="pointsEndpoints.overview" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!overview" state="error" :message="errorMessage" @retry="load" />

      <template v-else>
        <section class="points__hero">
          <p class="dc-section-label">可用积分</p>
          <p class="points__balance">{{ formatInteger(overview.balance.availablePoints) }}</p>
          <p class="dc-hint">
            充值获得 {{ formatInteger(overview.balance.rechargedPoints) }} · 赠送
            {{ formatInteger(overview.balance.grantedPoints) }} · 累计消耗
            {{ formatInteger(overview.balance.consumedPoints) }}
          </p>
        </section>

        <section class="points__stats">
          <div class="dc-card dc-card--flat">
            <p class="dc-section-label">本月消耗</p>
            <p class="points__stat">{{ formatInteger(overview.monthlyConsumedPoints) }}</p>
          </div>
          <div class="dc-card dc-card--flat">
            <p class="dc-section-label">本月任务数</p>
            <p class="points__stat">{{ overview.monthlyTaskCount }}</p>
          </div>
          <div class="dc-card dc-card--flat">
            <p class="dc-section-label">平均每任务</p>
            <p class="points__stat">{{ formatInteger(overview.averagePointsPerTask) }}</p>
          </div>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.points {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.points__body {
  display: grid;
  max-width: 760px;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.points__hero {
  display: grid;
  gap: var(--dc-space-1);
  padding: var(--dc-space-6);
  border-radius: var(--dc-radius);
  background: var(--dc-accent-weak);
}

.points__balance {
  font-size: 40px;
  font-weight: 600;
  line-height: 1.1;
}

.points__stats {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: repeat(3, 1fr);
}

.points__stats > div {
  display: grid;
  gap: var(--dc-space-1);
}

.points__stat {
  font-size: var(--dc-text-xl);
  font-weight: 600;
}
</style>
