<script setup lang="ts">
/**
 * 积分明细。类型筛选与分页由服务端处理。
 * 目标接口 GET /api/client/v1/points/flows
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { PageResult } from '../../../api/contract/common'
import type { PointsFlowRecord, PointsFlowType } from '../../../api/contract/points'
import { apiErrorMessage } from '../../../api/core/errors'
import { pointsEndpoints } from '../../../api/endpoints'
import { getPointsFlows } from '../../../api/modules/points'
import AssistantAvatar from '../../components/shared/AssistantAvatar.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime, formatInteger, formatSignedPoints } from '../../utils/format'

const router = useRouter()

const PAGE_SIZE = 30

const page = ref<PageResult<PointsFlowRecord> | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const flowType = ref<PointsFlowType | ''>('')
const pageNo = ref(1)

const typeText: Readonly<Record<PointsFlowType, string>> = {
  RECHARGE: '充值',
  CONSUME: '消耗',
  GRANT: '赠送',
  RELEASE: '退款',
  REFUND: '退款',
}

const filterOptions: readonly { readonly value: PointsFlowType; readonly label: string }[] = [
  { value: 'RECHARGE', label: '充值' },
  { value: 'CONSUME', label: '消耗' },
  { value: 'GRANT', label: '赠送' },
  { value: 'REFUND', label: '退款' },
]

const totalPages = computed(() => page.value?.totalPages ?? 1)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    page.value = await getPointsFlows({
      pageNo: pageNo.value,
      pageSize: PAGE_SIZE,
      type: flowType.value === '' ? undefined : flowType.value,
    })
  } catch (error) {
    page.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

watch(flowType, () => {
  pageNo.value = 1
  void load()
})
watch(pageNo, () => void load())

onMounted(() => void load())
</script>

<template>
  <div class="flows">
    <PageHeader title="积分明细" description="每一笔变动都有记录">
      <template #actions>
        <select v-model="flowType" class="dc-input flows__select">
          <option value="">全部类型</option>
          <option v-for="option in filterOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'points-overview' })">
          返回
        </button>
      </template>
    </PageHeader>

    <div class="flows__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="pointsEndpoints.flows" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!page" state="error" :message="errorMessage" @retry="load" />
      <RequestState
        v-else-if="page.items.length === 0"
        state="empty"
        empty-title="还没有积分变动"
        empty-description="充值和任务消耗都会记录在这里。"
      />

      <template v-else>
        <ul class="flows__list">
          <li v-for="flow in page.items" :key="flow.flowId" class="flows__row">
            <AssistantAvatar
              v-if="flow.assistantName"
              :url="flow.assistantAvatarUrl"
              :name="flow.assistantName"
              :size="30"
            />
            <span v-else class="flows__type-chip dc-chip">{{ typeText[flow.type] ?? flow.type }}</span>

            <span class="flows__meta">
              <span class="dc-truncate">{{ flow.description }}</span>
              <span class="dc-hint">
                {{ formatDateTime(flow.createdAt) }}
                <template v-if="flow.assistantName"> · {{ flow.assistantName }}</template>
                <template v-if="flow.orderNumber"> · 订单 {{ flow.orderNumber }}</template>
              </span>
            </span>

            <span class="flows__amount dc-mono" :class="flow.changedPoints.startsWith('-') ? 'flows__amount--out' : 'flows__amount--in'">
              {{ formatSignedPoints(flow.changedPoints) }}
            </span>
            <span class="dc-hint dc-mono flows__balance">余 {{ formatInteger(flow.balanceAfter) }}</span>
          </li>
        </ul>

        <div v-if="totalPages > 1" class="dc-row flows__pager">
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
.flows {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.flows__body {
  display: grid;
  max-width: 860px;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.flows__select {
  width: 130px;
}

.flows__list {
  display: grid;
  gap: var(--dc-space-1);
}

.flows__row {
  display: flex;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3);
  border-bottom: 1px solid var(--dc-border);
}

.flows__type-chip {
  flex: none;
}

.flows__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}

.flows__amount {
  flex: none;
  font-weight: 600;
}

.flows__amount--in {
  color: var(--dc-accent);
}

.flows__amount--out {
  color: var(--dc-text);
}

.flows__balance {
  width: 96px;
  flex: none;
  text-align: right;
}

.flows__pager {
  justify-content: center;
}
</style>
