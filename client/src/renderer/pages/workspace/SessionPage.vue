<script setup lang="ts">
/**
 * 会话工作室。消息流 + 任务进度 + 输入区。
 *
 * 会话隔离：路由参数变化时整体重载，不复用上一会话的消息、资料与任务。
 * 高消耗任务需要用户确认积分后才执行，这里只跳转到确认页，不自动扣费。
 */
import { computed, ref, watch } from 'vue'
import type { SessionWorkspace } from '../../../electron/preload'
import { useRoute, useRouter } from 'vue-router'
import type { TaskDetail } from '../../../api/contract/task'
import { apiErrorMessage } from '../../../api/core/errors'
import { getSession, sendMessage } from '../../../api/modules/session'
import {
  createTask,
  confirmTask,
  estimateTaskPoints,
  getTask,
} from '../../../api/modules/task'
import { useAssistantStore } from '../../../stores/assistant-store'
import { useConnectionStore } from '../../../stores/connection-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import RequestState from '../../components/shared/RequestState.vue'
import MessageBubble from '../../components/workspace/MessageBubble.vue'
import MessageComposer from '../../components/workspace/MessageComposer.vue'
import SessionHeader from '../../components/workspace/SessionHeader.vue'
import StreamingAssistantMessage from '../../components/workspace/StreamingAssistantMessage.vue'
import SessionOpeningMessage from '../../components/workspace/SessionOpeningMessage.vue'
import TaskProgressCard from '../../components/workspace/TaskProgressCard.vue'
import { useSessionTaskRuntime } from '../../composables/task/use-session-task-runtime'
import { useSessionContext } from '../../composables/session/use-session-context'
import { useSessionAutoScroll } from '../../composables/session/use-session-auto-scroll'
import { useSessionTitleRefresh } from '../../composables/session/use-session-title-refresh'
import { useSessionMaterialActions } from '../../composables/session/use-session-material-actions'
import { newIdempotencyKey } from '../../utils/idempotency'
import { prepareSessionAttachments } from '../../utils/session-attachments'

const route = useRoute()
const router = useRouter()
const assistants = useAssistantStore()
const connection = useConnectionStore()
const workspace = useWorkspaceStore()
const actionError = ref<string | null>(null)
const localWorkspace = ref<SessionWorkspace | null>(null)
const streamElement = ref<HTMLElement | null>(null)

const sessionId = computed(() => String(route.params.sessionId))
const session = computed(() => workspace.activeSession)
const taskRuntime = useSessionTaskRuntime(session, actionError)
const sessionContext = useSessionContext(sessionId)
const refreshSessionTitle = useSessionTitleRefresh(session, actionError)
const materialActions = useSessionMaterialActions(session, actionError)
let routeLoadSequence = 0
const ACTIVE_TASK_STATUSES = new Set([
  'CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD',
])
/** 离线或当前会话仍有任务时禁止重复发起，避免覆盖本地成果动作的跟踪。 */
const composerDisabledReason = computed(() => {
  if (connection.cloudFeaturesDisabledReason) return connection.cloudFeaturesDisabledReason
  const task = workspace.activeTask
  return task?.sessionId === sessionId.value && ACTIVE_TASK_STATUSES.has(task.status)
    ? '当前任务正在创建内容或成果，请等待完成，或先点击“中断”'
    : null
})
async function handleSend(content: string, materialIds: readonly string[]): Promise<void> {
  if (!session.value) return
  if (composerDisabledReason.value) {
    actionError.value = composerDisabledReason.value
    return
  }
  workspace.sending = true
  actionError.value = null
  try {
    const desktop = window.dongclawDesktop
    const { mediaInputs, messageAttachments } = await prepareSessionAttachments(
      desktop, session.value.sessionId, workspace.materials, materialIds,
    )
    const result = await sendMessage(
      { sessionId: session.value.sessionId, content, materialIds },
      newIdempotencyKey(),
    )
    if (materialIds.length > 0) {
      if (!desktop) throw new Error('Windows 客户端无法保存消息图片资料')
      await desktop.bindSessionMaterials(
        session.value.sessionId,
        result.message.messageId,
        materialIds,
      )
      await workspace.loadMaterials(session.value.sessionId)
    }
    const sentMessage = messageAttachments.length === 0
      ? result.message
      : { ...result.message, attachments: [...result.message.attachments, ...messageAttachments] }
    workspace.messages = [...workspace.messages, sentMessage]
    workspace.state = 'ready'
    await refreshSessionTitle()
    /* 兼容服务端直接返回待确认任务；确认前绝不自动执行扣费任务。 */
    if (result.pendingTaskId) {
      await confirmAndObserve(result.pendingTaskId)
      return
    }
    if (result.message.taskId) {
      const detail = await getTask(result.message.taskId)
      if (detail.status === 'CREATED') await confirmAndObserve(detail.taskId)
      else {
        workspace.setActiveTask(detail)
        taskRuntime.observe(detail.taskId)
      }
      return
    }
    /* 消息与任务是两个幂等接口。消息落库后必须显式创建任务，不能在前端模拟。 */
    const detail = await createTask({
      sessionId: session.value.sessionId,
      messageId: result.message.messageId,
      /* 本机文件能力为全路径只读；服务端只在明确的本地读取或成果请求中生成动作。 */
      localWorkspaceEnabled: true,
      mediaInputs,
    }, newIdempotencyKey())
    await confirmAndObserve(detail.taskId)
    await assistants.loadRunningTasks()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    workspace.sending = false
  }
}

/** 普通对话在输入区内直接预留积分并启动，不再打断用户弹出确认页。 */
async function confirmAndObserve(taskId: string): Promise<void> {
  const estimate = await estimateTaskPoints(taskId)
  if (!estimate.balanceSufficient) {
    throw new Error(`积分不足：需要 ${estimate.totalPoints}，当前可用 ${estimate.currentBalance}`)
  }
  const detail = await confirmTask(
    { taskId, acknowledgedPoints: estimate.totalPoints },
    newIdempotencyKey(),
  )
  workspace.setActiveTask(detail)
  taskRuntime.observe(detail.taskId)
}

async function handleCancelTask(taskId: string): Promise<void> {
  await taskRuntime.cancel(taskId)
}

async function handleRetryTask(taskId: string): Promise<void> {
  await taskRuntime.retry(taskId)
}

/** 路由参数变化即重载；侧栏点击已经预载过时避免重复请求。 */
watch(
  sessionId,
  async (id) => {
    const sequence = ++routeLoadSequence
    taskRuntime.stop()
    actionError.value = null
    try {
      localWorkspace.value = (await window.dongclawDesktop?.readSessionWorkspace(id)) ?? null
    } catch (error) {
      localWorkspace.value = null
      actionError.value = apiErrorMessage(error)
    }
    if (sequence !== routeLoadSequence) return
    /* 从侧栏进入时 store 已预载，避免重复请求。 */
    if (workspace.activeSession?.sessionId === id && workspace.state !== 'idle') {
      await taskRuntime.restore(id)
      if (sequence !== routeLoadSequence) return
      await sessionContext.load()
      return
    }

    /* 直接打开链接或刷新页面时 activeSession 为空，按 id 拉取会话摘要。 */
    try {
      const summary = await getSession(id)
      if (sequence !== routeLoadSequence) return
      await workspace.loadSession(summary)
      if (sequence !== routeLoadSequence) return
      await taskRuntime.restore(id)
      if (sequence !== routeLoadSequence) return
      await sessionContext.load()
    } catch (error) {
      workspace.resetForSession(null)
      actionError.value = apiErrorMessage(error)
    }
  },
  { immediate: true },
)

const activeTask = computed<TaskDetail | null>(() => workspace.activeTask)
const resultsByTask = computed(() => {
  const grouped = new Map<string, typeof workspace.results>()
  for (const result of workspace.results) {
    grouped.set(result.taskId, [...(grouped.get(result.taskId) ?? []), result])
  }
  return grouped
})
const showStreamingMessage = computed(() => activeTask.value !== null && [
  'CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD',
].includes(activeTask.value.status))

useSessionAutoScroll(
  streamElement,
  sessionId,
  computed(() => activeTask.value?.streamRevision ?? 0),
  computed(() => workspace.messages.length),
)

watch(
  () => workspace.messages.length,
  () => void sessionContext.load(),
)
</script>

<template>
  <div class="session">
    <SessionHeader :session="session" :local-workspace="localWorkspace" />

    <div ref="streamElement" class="session__stream dc-scroll">
      <RequestState v-if="workspace.state === 'loading'" state="loading" />
      <RequestState
        v-else-if="workspace.state === 'error'"
        :state="connection.offline ? 'offline' : 'error'"
        :message="workspace.errorMessage"
        @retry="session && workspace.loadSession(session)"
      />

      <template v-else-if="workspace.state === 'empty'">
        <SessionOpeningMessage
          :assistant-name="session?.assistantName ?? null"
          :assistant-avatar-url="session?.assistantAvatarUrl ?? null"
          :opening="workspace.opening"
          :error-message="workspace.openingErrorMessage"
          @retry="workspace.loadOpening(sessionId)"
          @prompt="handleSend($event, [])"
        />
      </template>

      <template v-else>
        <button
          v-if="workspace.hasMoreMessages"
          class="dc-button dc-button--text session__more"
          type="button"
          @click="workspace.loadOlderMessages"
        >
          加载更早的消息
        </button>

        <MessageBubble
          v-for="message in workspace.messages"
          :key="message.messageId"
          :message="message"
          :assistant-name="session?.assistantName ?? null"
          :assistant-avatar-url="session?.assistantAvatarUrl ?? null"
          :generated-results="message.taskId ? resultsByTask.get(message.taskId) ?? [] : []"
          @open-result="router.push({ name: 'result-preview', params: { fileId: $event } })"
        />

        <StreamingAssistantMessage
          v-if="showStreamingMessage && activeTask"
          :text="activeTask.streamingText"
          :assistant-name="session?.assistantName ?? null"
          :assistant-avatar-url="session?.assistantAvatarUrl ?? null"
        />

        <TaskProgressCard
          v-if="activeTask"
          :task="activeTask"
          @cancel="handleCancelTask"
          @retry="handleRetryTask"
          @open-result="(fileId) => router.push({ name: 'result-preview', params: { fileId } })"
        />
      </template>

      <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      <p v-if="workspace.materialsErrorMessage" class="dc-hint dc-hint--danger">
        会话资料加载失败：{{ workspace.materialsErrorMessage }}
        <button class="dc-button dc-button--text" type="button" @click="workspace.loadMaterials(sessionId)">重试</button>
      </p>
      <p v-if="workspace.resultsErrorMessage" class="dc-hint dc-hint--danger">
        会话成果加载失败：{{ workspace.resultsErrorMessage }}
        <button class="dc-button dc-button--text" type="button" @click="workspace.loadResults(sessionId)">重试</button>
      </p>
    </div>

    <MessageComposer
      v-if="session"
      class="session__composer"
      :session-id="sessionId"
      :materials="workspace.materials"
      :sending="workspace.sending"
      :disabled-reason="composerDisabledReason"
      :context-status="sessionContext.status.value"
      :context-loading="sessionContext.loading.value"
      :context-compacting="sessionContext.compacting.value"
      :context-error-message="sessionContext.errorMessage.value"
      @send="handleSend"
      @upload="materialActions.upload"
      @remove-material="materialActions.remove"
      @compact-context="sessionContext.compact"
      @retry-context="sessionContext.load"
    />

  </div>
</template>

<style scoped src="./session-page.css"></style>
