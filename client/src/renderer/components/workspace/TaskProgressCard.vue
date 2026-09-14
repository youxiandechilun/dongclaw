<script setup lang="ts">
/** 运行态保持紧凑；只有失败原因或成果文件需要完整任务区域。 */
import { computed } from 'vue'
import type { TaskDetail, TaskStatus } from '../../../api/contract/task'
import FileTypeGlyph from '../shared/FileTypeGlyph.vue'
import StepList from '../shared/StepList.vue'
import type { StepRow } from '../shared/StepList.vue'
import { formatBytes, formatInteger } from '../../utils/format'

const props = defineProps<{ readonly task: TaskDetail }>()

const emit = defineEmits<{
  cancel: [taskId: string]
  retry: [taskId: string]
  openResult: [fileId: string]
}>()

const statusLabels: Readonly<Record<TaskStatus, string>> = {
  CREATED: '正在准备',
  POINTS_RESERVED: '正在准备执行',
  RUNNING: '正在生成',
  WAITING_LOCAL: '等待本地操作',
  WAITING_DOWNLOAD: '正在整理成果',
  SUCCEEDED: '正在完成',
  FAILED: '执行失败',
  CANCELLED: '已中断',
  SETTLED: '已完成',
}

const steps = computed<readonly StepRow[]>(() =>
  props.task.steps.map((step) => ({
    key: step.stepId,
    label: step.label,
    state: step.state,
    progressPercent: step.progressPercent,
  })),
)

const cancellable = computed(() =>
  ['CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD']
    .includes(props.task.status),
)
const processing = computed(() => cancellable.value || props.task.status === 'SUCCEEDED')
const failed = computed(() => props.task.status === 'FAILED' || props.task.failureReason !== null)
const showDetails = computed(() => failed.value || props.task.resultFiles.length > 0)
const currentLabel = computed(() =>
  props.task.steps.find((step) => step.state === 'RUNNING')?.label
  ?? statusLabels[props.task.status],
)
</script>

<template>
  <div v-if="processing" class="task-running" role="status" aria-live="polite">
    <span class="task-running__spinner" aria-hidden="true" />
    <span class="task-running__label">{{ currentLabel }}</span>
    <button
      v-if="cancellable"
      class="task-running__cancel"
      type="button"
      @click="emit('cancel', task.taskId)"
    >
      中断
    </button>
  </div>

  <p v-else-if="task.status === 'CANCELLED' && !showDetails" class="task-quiet-status">
    已中断
  </p>

  <section v-else-if="showDetails" class="task-details" :class="{ 'task-details--failed': failed }">
    <header class="task-details__head">
      <span class="task-details__name">{{ task.taskName }}</span>
      <span class="task-details__status">{{ statusLabels[task.status] }}</span>
    </header>

    <StepList v-if="task.steps.length > 0" :steps="steps" />

    <div v-if="failed" class="task-details__failure">
      <p class="dc-hint dc-hint--danger">{{ task.failureReason ?? '任务执行失败，请重试。' }}</p>
      <p v-if="task.releasedPoints" class="dc-hint">
        未消耗积分已退回 {{ formatInteger(task.releasedPoints) }}
      </p>
    </div>

    <ul v-if="task.resultFiles.length > 0" class="task-details__results">
      <li v-for="file in task.resultFiles" :key="file.fileId">
        <button class="task-details__result" type="button" @click="emit('openResult', file.fileId)">
          <FileTypeGlyph :kind="'OTHER'" :size="30" />
          <span class="task-details__result-body">
            <span class="dc-truncate">{{ file.fileName }}</span>
            <span class="dc-hint">{{ formatBytes(file.sizeBytes) }}</span>
          </span>
        </button>
      </li>
    </ul>

    <button
      v-if="failed && task.retryable"
      class="dc-button dc-button--outlined task-details__retry"
      type="button"
      @click="emit('retry', task.taskId)"
    >
      重试
    </button>
  </section>
</template>

<style scoped>
.task-running {
  display: flex;
  width: fit-content;
  min-height: 28px;
  align-items: center;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
}

.task-running__spinner {
  width: 14px;
  height: 14px;
  border: 2px solid var(--dc-border);
  border-top-color: var(--dc-accent-strong);
  border-radius: 50%;
  animation: task-spin 700ms linear infinite;
}

.task-running__label { line-height: 1.4; }

.task-running__cancel {
  padding: 2px 4px;
  border: 0;
  background: transparent;
  color: var(--dc-text-sub);
  cursor: pointer;
  font: inherit;
}

.task-running__cancel:hover,
.task-running__cancel:focus-visible {
  color: var(--dc-danger);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.task-quiet-status {
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
}

.task-details {
  display: grid;
  max-width: 720px;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
}

.task-details--failed { border-color: var(--dc-danger); }

.task-details__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--dc-space-2);
}

.task-details__name { font-weight: 600; }

.task-details__status {
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
}

.task-details__failure {
  display: grid;
  gap: var(--dc-space-1);
}

.task-details__results {
  display: grid;
  gap: var(--dc-space-2);
}

.task-details__result {
  display: flex;
  width: 100%;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-2);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
  cursor: pointer;
  text-align: left;
}

.task-details__result:hover { background: var(--dc-hover); }

.task-details__result-body {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.task-details__retry { width: fit-content; }

@keyframes task-spin {
  to { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .task-running__spinner { animation: none; }
}
</style>
