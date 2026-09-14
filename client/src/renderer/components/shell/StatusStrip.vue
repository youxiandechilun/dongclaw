<script setup lang="ts">
/**
 * 底部细状态条：U 盘剩余空间、连接状态、安全退出。
 * 写入中禁止直接退出，按钮置灰并说明原因。
 */
import { computed } from 'vue'
import { useConnectionStore } from '../../../stores/connection-store'
import { useDeviceStore } from '../../../stores/device-store'
import { formatBytes } from '../../utils/format'

const connection = useConnectionStore()
const device = useDeviceStore()

const emit = defineEmits<{ safeExit: [] }>()

const spaceText = computed(() => {
  const storage = device.storage
  if (!storage) return '剩余空间等待本地检测'
  return `剩余 ${formatBytes(storage.freeBytes)} / ${formatBytes(storage.totalBytes)}`
})

const exitDisabledReason = computed(() => {
  if (device.writing) return '正在写入 U 盘，无法安全退出。'
  if (!device.safeExit) return '尚未获取安全退出预检结果。'
  return device.safeExit.blockingReason
})
</script>

<template>
  <footer class="status-strip">
    <span class="dc-row status-strip__cell">
      <span class="dc-dot" :class="device.writing ? 'dc-dot--clay' : device.canExitSafely ? 'dc-dot--accent' : ''" aria-hidden="true" />
      {{ device.statusLabel }}
    </span>
    <span class="status-strip__cell">{{ spaceText }}</span>
    <span class="dc-grow" />
    <span class="dc-row status-strip__cell">
      <span
        class="dc-dot"
        :class="connection.offline ? 'dc-dot--danger' : connection.status === 'connected' ? 'dc-dot--accent' : ''"
        aria-hidden="true"
      />
      {{ connection.label }}
    </span>
    <button
      class="dc-button dc-button--text"
      type="button"
      :disabled="!device.canExitSafely"
      :title="exitDisabledReason ?? '当前可以安全退出'"
      @click="emit('safeExit')"
    >
      安全退出
    </button>
  </footer>
</template>

<style scoped>
.status-strip {
  display: flex;
  height: 28px;
  align-items: center;
  gap: var(--dc-space-4);
  padding: 0 var(--dc-space-4);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
}

.status-strip__cell {
  gap: var(--dc-space-2);
  white-space: nowrap;
}
</style>
