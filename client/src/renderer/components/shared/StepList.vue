<script setup lang="ts">
/**
 * 步骤 / 检查项列表。启动自检、任务清单、安装进度、安装校验共用。
 * 状态与进度全部来自接口，组件不推算。
 */
import { CircleCheck, CircleClose, Clock, Remove, Warning } from '@element-plus/icons-vue'
export interface StepRow {
  readonly key: string
  readonly label: string
  readonly state: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'WARNING' | 'SKIPPED'
  readonly detail?: string | null
  readonly progressPercent?: number | null
}

defineProps<{ readonly steps: readonly StepRow[] }>()

const statusIcon = {
  PENDING: Clock,
  RUNNING: Clock,
  SUCCEEDED: CircleCheck,
  FAILED: CircleClose,
  WARNING: Warning,
  SKIPPED: Remove,
}
</script>

<template>
  <ul class="step-list">
    <li v-for="step in steps" :key="step.key" class="step-list__row">
      <span v-if="step.state === 'RUNNING'" class="dc-spinner" aria-hidden="true" />
      <span v-else class="step-list__glyph" :class="`step-list__glyph--${step.state.toLowerCase()}`" aria-hidden="true">
        <component :is="statusIcon[step.state]" />
      </span>
      <span class="step-list__body">
        <span class="step-list__label">{{ step.label }}</span>
        <span v-if="step.detail" class="dc-hint">{{ step.detail }}</span>
        <span v-if="step.progressPercent !== null && step.progressPercent !== undefined" class="dc-progress">
          <span class="dc-progress__bar" :style="{ width: `${step.progressPercent}%` }" />
        </span>
      </span>
    </li>
  </ul>
</template>

<style scoped>
.step-list {
  display: grid;
  gap: var(--dc-space-1);
}

.step-list__row {
  display: flex;
  align-items: flex-start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-2) 0;
}

.step-list__glyph {
  display: inline-grid;
  width: 16px;
  height: 16px;
  flex: none;
  margin-top: 2px;
  color: var(--dc-text-sub);
  place-items: center;
}

.step-list__glyph :deep(svg) {
  width: 16px;
  height: 16px;
}

.step-list__glyph--succeeded {
  color: var(--dc-accent);
}

.step-list__glyph--failed {
  color: var(--dc-danger);
}

.step-list__glyph--warning {
  color: var(--dc-clay);
}

.step-list__body {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: var(--dc-space-1);
}

.step-list__label {
  font-size: var(--dc-text-base);
}

.step-list .dc-spinner {
  margin-top: 3px;
}
</style>
