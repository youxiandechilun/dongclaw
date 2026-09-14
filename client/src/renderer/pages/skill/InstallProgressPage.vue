<script setup lang="ts">
/**
 * 安装进度。下载、验签、写入 U 盘、更新能力四步，状态与进度全部来自服务端。
 *
 * 写入 U 盘期间提示不要拔出设备。失败时展示服务端给出的原因，不本地编造。
 */
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { SkillInstallProgress, SkillInstallationState } from '../../../api/contract/skill'
import { apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { skillEndpoints } from '../../../api/endpoints'
import { cancelInstall, getInstallProgress } from '../../../api/modules/skill'
import { useDeviceStore } from '../../../stores/device-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import StepList from '../../components/shared/StepList.vue'
import type { StepRow } from '../../components/shared/StepList.vue'
import { formatBytes } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const device = useDeviceStore()

const installationId = computed(() => String(route.params.installationId))
const progress = ref<SkillInstallProgress | null>(null)
const state = ref<SkillInstallationState | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const cancelling = ref(false)
let subscription: LiveSubscription | null = null

const steps = computed<readonly StepRow[]>(() =>
  (progress.value?.steps ?? []).map((step) => ({
    key: step.key,
    label: step.label,
    state: step.state,
    progressPercent: step.progressPercent,
  })),
)

const writingToDevice = computed(
  () => progress.value?.steps.some((step) => step.key === 'WRITE_DEVICE' && step.state === 'RUNNING') === true,
)

function stopWatching(): void {
  subscription?.stop()
  subscription = null
}

function start(): void {
  loading.value = true
  errorMessage.value = null
  stopWatching()
  subscription = subscribeLive<SkillInstallationState, SkillInstallProgress>({
    pollOnce: (signal) => getInstallProgress(installationId.value, signal),
    isTerminal: (next) => next !== 'RUNNING',
    onUpdate: (result) => {
      loading.value = false
      state.value = result.state
      if (result.payload) progress.value = result.payload
    },
    onComplete: () => {
      /* 安装会占用 U 盘空间，结束后刷新真实存储数据。 */
      void device.loadStorage()
      void device.refreshWriteState()
    },
    onError: (error) => {
      loading.value = false
      errorMessage.value = error.message
    },
  })
}

async function cancel(): Promise<void> {
  cancelling.value = true
  errorMessage.value = null
  try {
    await cancelInstall(installationId.value)
    stopWatching()
    state.value = 'CANCELLED'
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    cancelling.value = false
  }
}

onMounted(start)
onUnmounted(stopWatching)
</script>

<template>
  <div class="install">
    <PageHeader
      :title="progress ? `正在安装 ${progress.skillName}` : '安装进度'"
      :description="progress?.targetAssistantName ?? null"
    />

    <div class="install__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="skillEndpoints.installProgress(installationId)" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!progress" state="error" :message="errorMessage" @retry="start" />

      <template v-else>
        <p class="dc-hint">安装包 {{ formatBytes(progress.packageSizeBytes) }}</p>

        <StepList :steps="steps" />

        <p v-if="writingToDevice" class="dc-hint dc-hint--clay">正在写入 U 盘，请不要拔出设备。</p>

        <p v-if="state === 'SUCCEEDED'" class="dc-hint">安装完成。</p>
        <p v-else-if="state === 'CANCELLED'" class="dc-hint dc-hint--clay">安装已取消。</p>
        <p v-else-if="state === 'FAILED'" class="dc-hint dc-hint--danger">
          {{ progress.failureReason ?? '后端未提供失败原因。' }}
        </p>

        <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
      </template>
    </div>

    <footer class="install__foot">
      <button
        v-if="state === 'RUNNING'"
        class="dc-button dc-button--text"
        type="button"
        :disabled="cancelling"
        @click="cancel"
      >
        <span v-if="cancelling" class="dc-spinner" aria-hidden="true" />
        取消安装
      </button>
      <button
        v-else
        class="dc-button dc-button--primary"
        type="button"
        @click="router.replace({ name: 'skill-installed' })"
      >
        查看已安装
      </button>
    </footer>
  </div>
</template>

<style scoped>
.install {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.install__body {
  display: grid;
  max-width: 640px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.install__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
