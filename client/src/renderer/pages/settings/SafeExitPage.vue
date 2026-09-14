<script setup lang="ts">
/**
 * 安全退出（产品第 12 章）。
 *
 * 写入 U 盘期间不允许直接退出，判定由服务端 precheck 给出，客户端不自行放行。
 * 目标接口 GET /api/client/v1/settings/safe-exit-precheck
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { SafeExitPrecheck } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { settingsEndpoints } from '../../../api/endpoints'
import { precheckSafeExit } from '../../../api/modules/settings'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'
import RequestState from '../../components/shared/RequestState.vue'

const router = useRouter()

const precheck = ref<SafeExitPrecheck | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const exitError = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    precheck.value = await precheckSafeExit()
  } catch (error) {
    precheck.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

/** 真正的退出由主进程执行，渲染进程只负责确认。 */
async function quit(): Promise<void> {
  const desktop = window.dongclawDesktop
  if (!desktop) {
    exitError.value = '当前不在客户端环境中，无法退出应用。'
    return
  }
  exitError.value = null
  try {
    await desktop.quitApplication()
  } catch (error) {
    exitError.value = apiErrorMessage(error)
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="退出 dongclaw" :width="440" @close="router.back()">
    <EndpointNotice method="GET" :endpoint="settingsEndpoints.safeExitPrecheck" />

    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!precheck" state="error" :message="loadError" compact @retry="load" />

    <template v-else-if="precheck.canExitSafely">
      <p>现在可以安全退出。</p>
      <p class="dc-hint">退出后手机端就不能给 dong虾 派活了。</p>
    </template>

    <template v-else>
      <p class="dc-hint dc-hint--danger">
        {{ precheck.blockingReason ?? '当前不能安全退出。' }}
      </p>
      <p v-if="precheck.writing" class="dc-hint dc-hint--clay">
        正在写入 U 盘，还有 {{ precheck.pendingWriteCount }} 项待写入，现在退出可能损坏数据。
      </p>
      <p v-if="precheck.runningTaskCount > 0" class="dc-hint">
        有 {{ precheck.runningTaskCount }} 个任务在跑，退出后它们会中断。
      </p>
    </template>

    <p v-if="exitError" class="dc-hint dc-hint--danger">{{ exitError }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">继续使用</button>
      <button class="dc-button dc-button--outlined" type="button" @click="load">重新检查</button>
      <button
        class="dc-button dc-button--danger"
        type="button"
        :disabled="!precheck?.canExitSafely"
        @click="quit"
      >
        退出
      </button>
    </template>
  </ModalShell>
</template>
