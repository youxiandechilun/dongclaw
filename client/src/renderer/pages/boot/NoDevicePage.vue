<script setup lang="ts">
/**
 * 未检测到 U 盘。检测由 Electron 主进程执行，这里只做引导与重试。
 */
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { checkAuthorization } from '../../../api/modules/device'
import DevelopmentEntry from '../../components/shared/DevelopmentEntry.vue'
import GateLayout from '../../layouts/GateLayout.vue'

const router = useRouter()
const checking = ref(false)
const errorMessage = ref<string | null>(null)

async function retryDetect(): Promise<void> {
  checking.value = true
  errorMessage.value = null
  try {
    const result = await checkAuthorization()
    if (result.authorized) void router.replace({ name: 'login' })
    else errorMessage.value = `设备当前状态：${result.status}，仍不可用。`
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    checking.value = false
  }
}
</script>

<template>
  <GateLayout title="未检测到授权 U 盘" subtitle="dongclaw 需要插入已授权的 U 盘才能运行">
    <ol class="guide">
      <li>确认 U 盘已插入本机 USB 接口。</li>
      <li>如已插入，尝试更换接口或重新插拔。</li>
      <li>确认 U 盘在系统中可以正常打开。</li>
    </ol>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <button class="dc-button dc-button--primary dc-button--block" type="button" :disabled="checking" @click="retryDetect">
      <span v-if="checking" class="dc-spinner" aria-hidden="true" />
      重新检测
    </button>

    <template #footer>
      <DevelopmentEntry target-name="workspace" />
    </template>
  </GateLayout>
</template>

<style scoped>
.guide {
  display: grid;
  gap: var(--dc-space-2);
  padding-left: var(--dc-space-5);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-base);
  list-style: decimal;
}
</style>
