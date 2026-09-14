<script setup lang="ts">
import { computed } from 'vue'
import { RefreshLeft } from '@element-plus/icons-vue'
import type { SessionContextStatus } from '../../../api/contract/session'

const props = defineProps<{
  readonly status: SessionContextStatus | null
  readonly loading: boolean
  readonly compacting: boolean
  readonly errorMessage: string | null
}>()

const emit = defineEmits<{ compact: []; retry: [] }>()

const percent = computed(() => Math.max(0, Math.min(100, props.status?.usagePercent ?? 0)))
const remainingLabel = computed(() => {
  if (!props.status) return '上下文容量暂不可用'
  const remaining = Math.max(0, props.status.remainingUnits)
  return `上下文已使用 ${percent.value}%，剩余约 ${Math.round(remaining / 1000)}K`
})
</script>

<template>
  <div class="context-control">
    <button
      class="context-control__action"
      type="button"
      :disabled="loading || compacting || !status?.compactionAvailable"
      :title="remainingLabel"
      @click="emit('compact')"
    >
      <span class="context-control__meter" aria-hidden="true">
        <svg viewBox="0 0 36 36">
          <circle class="context-control__track" cx="18" cy="18" r="15.5" />
          <circle
            class="context-control__value"
            cx="18"
            cy="18"
            r="15.5"
            pathLength="100"
            :stroke-dashoffset="100 - percent"
          />
        </svg>
        <span>{{ percent }}</span>
      </span>
      <RefreshLeft class="context-control__icon" aria-hidden="true" />
      <span>{{ compacting ? '正在压缩' : '手动压缩' }}</span>
    </button>
    <button
      v-if="errorMessage"
      class="context-control__retry"
      type="button"
      title="重新读取上下文容量"
      @click="emit('retry')"
    >
      容量读取失败，重试
    </button>
    <span class="sr-only" role="status">{{ remainingLabel }}</span>
  </div>
</template>

<style scoped>
.context-control { display: flex; align-items: center; gap: var(--dc-space-2); }

.context-control__action {
  display: inline-flex;
  min-height: 40px;
  align-items: center;
  gap: 7px;
  padding: 3px 10px 3px 4px;
  border: 0;
  border-radius: 999px;
  background: var(--dc-surface-strong);
  color: var(--dc-text-sub);
  cursor: pointer;
  font: inherit;
  font-size: var(--dc-text-sm);
  transition: background 140ms ease-out, color 140ms ease-out;
}

.context-control__action:hover:not(:disabled) {
  background: var(--dc-hover);
  color: var(--dc-text);
}

.context-control__action:focus-visible {
  outline: 2px solid var(--dc-accent);
  outline-offset: 2px;
}

.context-control__action:disabled { cursor: not-allowed; opacity: 0.58; }

.context-control__meter {
  position: relative;
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  color: var(--dc-text);
  font-size: 9px;
  font-variant-numeric: tabular-nums;
}

.context-control__meter svg { position: absolute; inset: 0; width: 100%; height: 100%; transform: rotate(-90deg); }
.context-control__track,
.context-control__value { fill: none; stroke-width: 3; }
.context-control__track { stroke: var(--dc-border); }
.context-control__value { stroke: var(--dc-accent-strong); stroke-linecap: round; stroke-dasharray: 100; transition: stroke-dashoffset 240ms ease-out; }
.context-control__icon { width: 15px; height: 15px; }

.context-control__retry {
  border: 0;
  background: transparent;
  color: var(--dc-danger);
  cursor: pointer;
  font: inherit;
  font-size: var(--dc-text-xs);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
</style>
