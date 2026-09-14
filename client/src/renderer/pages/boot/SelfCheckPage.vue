<script setup lang="ts">
/**
 * 启动自检（产品第 8 章）。七项检查的清单、状态与建议动作全部由接口返回，
 * 客户端不预设通过结论。接口未实现时页面显示真实失败并允许重试。
 *
 * 目标接口 POST /api/client/v1/boot/self-check
 */
import { CircleCheck, Connection, Warning } from '@element-plus/icons-vue'
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { SelfCheckReport } from '../../../api/contract/boot'
import { apiErrorMessage } from '../../../api/core/errors'
import { bootEndpoints } from '../../../api/endpoints'
import { useConnectionStore } from '../../../stores/connection-store'
import DevelopmentEntry from '../../components/shared/DevelopmentEntry.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import StepList from '../../components/shared/StepList.vue'
import type { StepRow } from '../../components/shared/StepList.vue'
import GateLayout from '../../layouts/GateLayout.vue'
import { collectSelfCheckReport } from '../../utils/self-check'

const router = useRouter()
const connection = useConnectionStore()

const report = ref<SelfCheckReport | null>(null)
const loading = ref(false)
const errorMessage = ref<string | null>(null)
const progressPercent = ref(0)
const phaseLabel = ref('等待开始')

const SELF_CHECK_STAGES = [
  { label: '正在读取本地运行环境', progress: 12, duration: 700 },
  { label: '正在核对工作目录与存储空间', progress: 30, duration: 800 },
  { label: '正在验证客户端组件', progress: 50, duration: 800 },
  { label: '正在连接后端与账户服务', progress: 72, duration: 900 },
  { label: '正在汇总检查结果', progress: 88, duration: 900 },
] as const

interface SelfCheckRequestSucceeded {
  readonly succeeded: true
  readonly value: SelfCheckReport
}

interface SelfCheckRequestFailed {
  readonly succeeded: false
  readonly error: unknown
}

type SelfCheckRequestOutcome = SelfCheckRequestSucceeded | SelfCheckRequestFailed

const wait = (duration: number): Promise<void> =>
  new Promise((resolve) => setTimeout(resolve, duration))

async function playSelfCheckSequence(): Promise<void> {
  for (const stage of SELF_CHECK_STAGES) {
    phaseLabel.value = stage.label
    progressPercent.value = stage.progress
    await wait(stage.duration)
  }
}

const steps = computed<readonly StepRow[]>(() =>
  (report.value?.items ?? []).map((item) => ({
    key: item.key,
    label: item.label,
    state: item.state === 'PASSED' ? 'SUCCEEDED' : item.state,
    detail: item.summary,
  })),
)

async function runSelfCheck(): Promise<void> {
  if (loading.value) return
  loading.value = true
  report.value = null
  errorMessage.value = null
  progressPercent.value = 0
  phaseLabel.value = '正在准备自检'
  try {
    const request = collectSelfCheckReport()
      .then<SelfCheckRequestOutcome>((value) => ({ succeeded: true, value }))
      .catch<SelfCheckRequestOutcome>((error: unknown) => ({ succeeded: false, error }))
    const [outcome] = await Promise.all([
      request,
      playSelfCheckSequence(),
    ])
    if (!outcome.succeeded) throw outcome.error

    phaseLabel.value = '自检完成'
    progressPercent.value = 100
    await wait(650)
    report.value = outcome.value
    connection.recordRequestOutcome(null)
  } catch (error) {
    report.value = null
    errorMessage.value = apiErrorMessage(error)
    connection.recordRequestOutcome(error)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <GateLayout
    title="启动自检"
    subtitle="检查授权、存储与服务可用性"
    :width="640"
    body-height="clamp(420px, calc(100vh - 280px), 486px)"
    :show-compact-logo="false"
  >
    <EndpointNotice method="POST" :endpoint="bootEndpoints.selfCheck" />

    <section class="self-check__panel" aria-label="启动自检状态">
      <div v-if="loading" class="self-check__stage" role="status" aria-live="polite">
        <div class="self-check__visual self-check__visual--running" aria-hidden="true">
          <span class="self-check__orbit self-check__orbit--outer">
            <i class="self-check__probe" />
          </span>
          <span class="self-check__orbit self-check__orbit--inner" />
          <span class="self-check__sweep" />
          <span class="self-check__core"><Connection /></span>
        </div>
        <div class="self-check__copy">
          <p class="dc-panel-title">正在执行启动自检</p>
          <p class="self-check__phase">{{ phaseLabel }}</p>
        </div>
        <div
          class="self-check__progress"
          role="progressbar"
          aria-label="启动自检进度"
          aria-valuemin="0"
          aria-valuemax="100"
          :aria-valuenow="progressPercent"
        >
          <div class="self-check__progress-meta">
            <span>自检进度</span>
            <span>{{ progressPercent }}%</span>
          </div>
          <span class="self-check__progress-track">
            <span class="self-check__progress-bar" :style="{ width: `${progressPercent}%` }" />
          </span>
        </div>
      </div>

      <div v-else-if="report" class="self-check__results">
        <div class="self-check__result-head">
          <span
            class="self-check__result-icon"
            :class="{ 'self-check__result-icon--warning': !report.allPassed }"
            aria-hidden="true"
          >
            <CircleCheck v-if="report.allPassed" />
            <Warning v-else />
          </span>
          <span>
            <strong>{{ report.allPassed ? '启动自检已完成' : '自检完成，发现待处理项目' }}</strong>
            <small>
              {{ report.allPassed ? '所有必要检查均已通过，可以进入登录界面。' : '请查看检查结果，并按提示处理后重新自检。' }}
            </small>
          </span>
        </div>
        <div class="self-check__result-list">
          <StepList :steps="steps" />
        </div>
        <div class="dc-row self-check__actions">
          <button
            v-if="report.allPassed"
            class="dc-button dc-button--primary"
            type="button"
            @click="router.push({ name: 'login' })"
          >
            进入登录
          </button>
          <button v-else class="dc-button dc-button--outlined" type="button" @click="runSelfCheck">
            重新自检
          </button>
          <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'diagnostics' })">
            查看详细诊断
          </button>
        </div>
      </div>

      <div v-else-if="errorMessage" class="self-check__stage self-check__error">
        <div class="self-check__copy">
          <p class="dc-panel-title">自检请求失败</p>
          <p class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
        </div>
        <button class="dc-button dc-button--outlined" type="button" @click="runSelfCheck">重新自检</button>
      </div>

      <div v-else class="self-check__stage">
        <div class="self-check__visual" aria-hidden="true">
          <span class="self-check__core"><Connection /></span>
        </div>
        <div class="self-check__copy">
          <p class="dc-panel-title">准备开始自检</p>
          <p class="dc-hint">将检查授权、工作目录、存储空间、客户端组件与服务连接。</p>
        </div>
        <button class="dc-button dc-button--primary" type="button" @click="runSelfCheck">开始自检</button>
      </div>
    </section>

    <template #footer>
      <DevelopmentEntry target-name="workspace" />
    </template>
  </GateLayout>
</template>

<style scoped src="./self-check.css"></style>
