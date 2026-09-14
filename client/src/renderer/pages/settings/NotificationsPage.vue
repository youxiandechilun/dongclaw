<script setup lang="ts">
/**
 * 通知中心。按分类筛选，跳转目标由后端给出。
 * 目标接口 GET /api/client/v1/notifications
 */
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { NotificationCategory, NotificationItem } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { settingsEndpoints } from '../../../api/endpoints'
import { getNotifications, markAllNotificationsRead } from '../../../api/modules/settings'
import { usePreferencesStore } from '../../../stores/preferences-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatRelativeTime } from '../../utils/format'

const router = useRouter()
const preferences = usePreferencesStore()

const items = ref<readonly NotificationItem[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const category = ref<NotificationCategory | ''>('')
const marking = ref(false)
const actionError = ref<string | null>(null)

const categoryText: Readonly<Record<NotificationCategory, string>> = {
  TASK: '任务',
  ACCOUNT: '账号',
  ANNOUNCEMENT: '公告',
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  if (!preferences.loaded) await preferences.load()
  if (preferences.preferences?.notificationsEnabled === false) {
    items.value = []
    loading.value = false
    return
  }
  try {
    items.value = await getNotifications(category.value === '' ? undefined : category.value)
  } catch (error) {
    items.value = []
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function markAllRead(): Promise<void> {
  marking.value = true
  actionError.value = null
  try {
    await markAllNotificationsRead()
    await load()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    marking.value = false
  }
}

/** 跳转目标由后端指定：优先任务详情，其次会话。 */
function open(item: NotificationItem): void {
  if (item.targetTaskId !== null) {
    void router.push({ name: 'task-detail', params: { taskId: item.targetTaskId } })
    return
  }
  if (item.targetSessionId !== null) {
    void router.push({ name: 'workspace-session', params: { sessionId: item.targetSessionId } })
  }
}

watch(category, () => void load())
onMounted(() => void load())
</script>

<template>
  <div class="notifications">
    <PageHeader title="通知" description="任务、账号与公告消息">
      <template #actions>
        <select v-model="category" class="dc-input notifications__select">
          <option value="">全部</option>
          <option v-for="(label, key) in categoryText" :key="key" :value="key">{{ label }}</option>
        </select>
        <button class="dc-button dc-button--text" type="button" :disabled="marking" @click="markAllRead">
          <span v-if="marking" class="dc-spinner" aria-hidden="true" />
          全部标为已读
        </button>
      </template>
    </PageHeader>

    <div class="notifications__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="settingsEndpoints.notifications" />

      <section v-if="preferences.preferences?.notificationsEnabled === false" class="notifications__disabled">
        <p class="dc-panel-title">通知提醒已关闭</p>
        <p class="dc-hint">任务与账号记录仍会保留，但客户端不主动加载或弹出提醒。</p>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'settings-preferences' })">
          前往通用设置
        </button>
      </section>

      <RequestState v-else-if="loading" state="loading" />
      <RequestState v-else-if="loadError" state="error" :message="loadError" @retry="load" />
      <RequestState
        v-else-if="items.length === 0"
        state="empty"
        empty-title="没有通知"
        empty-description="任务完成、账号变动和公告会出现在这里。"
      />

      <ul v-else class="notifications__list">
        <li v-for="item in items" :key="item.notificationId">
          <button
            class="notifications__row"
            :class="{ 'notifications__row--unread': !item.read }"
            type="button"
            :disabled="item.targetTaskId === null && item.targetSessionId === null"
            @click="open(item)"
          >
            <span class="dc-chip notifications__chip">{{ categoryText[item.category] ?? item.category }}</span>
            <span class="notifications__meta">
              <span class="notifications__title">{{ item.title }}</span>
              <span class="dc-hint">{{ item.body }}</span>
            </span>
            <span class="dc-hint notifications__time">{{ formatRelativeTime(item.createdAt) }}</span>
          </button>
        </li>
      </ul>

      <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
    </div>
  </div>
</template>

<style scoped>
.notifications {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.notifications__body {
  display: grid;
  max-width: 720px;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.notifications__select {
  width: 110px;
}

.notifications__disabled {
  display: grid;
  justify-items: start;
  gap: var(--dc-space-2);
  padding: var(--dc-space-4) 0;
}

.notifications__list {
  display: grid;
  gap: var(--dc-space-2);
}

.notifications__row {
  display: flex;
  width: 100%;
  align-items: flex-start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3) var(--dc-space-4);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  text-align: left;
}

.notifications__row:disabled {
  cursor: default;
}

.notifications__row--unread {
  border-color: var(--dc-accent);
  background: var(--dc-accent-tint);
}

.notifications__chip {
  flex: none;
}

.notifications__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}

.notifications__title {
  font-weight: 600;
}

.notifications__time {
  flex: none;
}
</style>
