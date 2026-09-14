<script setup lang="ts">
/**
 * 任务详情。状态订阅真实接口，客户端不推算进度也不模拟完成。
 * 目标接口 GET /api/client/v1/tasks/{taskId}
 */
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { TaskDetail } from '../../../api/contract/task'
import { apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { taskEndpoints } from '../../../api/endpoints'
import { cancelTask, getTask, getTaskStatus, retryTask } from '../../../api/modules/task'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import TaskProgressCard from '../../components/workspace/TaskProgressCard.vue'
import { formatDateTime } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()

const taskId = computed(() => String(route.params.taskId))
const task = ref<TaskDetail | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
let subscription: LiveSubscription | null = null

function stopWatching(): void {
  subscription?.stop()
  subscription = null
}

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    task.value = await getTask(taskId.value)
    if (['CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD'].includes(task.value.status)) {
      subscription = subscribeLive({
        pollOnce: (signal) => getTaskStatus(taskId.value, signal),
        isTerminal: (status) => ['SUCCEEDED', 'FAILED', 'CANCELLED', 'SETTLED'].includes(status),
        onUpdate: (result) => {
          if (result.payload) task.value = result.payload
        },
        onError: (error) => {
          errorMessage.value = error.message
        },
      })
    }
  } catch (error) {
    task.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function handleCancel(id: string): Promise<void> {
  errorMessage.value = null
  try {
    task.value = await cancelTask({ taskId: id, reason: '用户在任务详情中断' })
    stopWatching()
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  }
}

async function handleRetry(id: string): Promise<void> {
  errorMessage.value = null
  try {
    task.value = await retryTask(id, newIdempotencyKey())
    await load()
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  }
}

onMounted(() => void load())
onUnmounted(stopWatching)
</script>

<template>
  <div class="task-detail">
    <PageHeader :title="task?.taskName ?? '任务详情'" :description="task?.assistantName ?? null">
      <template #actions>
        <button
          v-if="task"
          class="dc-button dc-button--text"
          type="button"
          @click="router.push({ name: 'workspace-session', params: { sessionId: task.sessionId } })"
        >
          回到会话
        </button>
      </template>
    </PageHeader>

    <div class="task-detail__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="taskEndpoints.detail(taskId)" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!task" state="error" :message="errorMessage" @retry="load" />

      <template v-else>
        <TaskProgressCard
          :task="task"
          @cancel="handleCancel"
          @retry="handleRetry"
          @open-result="(fileId) => router.push({ name: 'result-preview', params: { fileId } })"
        />
        <p class="dc-hint">创建时间 {{ formatDateTime(task.createdAt) }}</p>
        <p v-if="task.finishedAt" class="dc-hint">结束时间 {{ formatDateTime(task.finishedAt) }}</p>
        <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.task-detail {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.task-detail__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}
</style>
