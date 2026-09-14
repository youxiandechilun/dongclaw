<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown, ArrowRight, Plus, Search } from '@element-plus/icons-vue'
import type { ChatSessionSummary } from '../../../api/contract/session'
import type { SessionSearchResult } from '../../../api/contract/session'
import { apiErrorMessage } from '../../../api/core/errors'
import { searchSessions } from '../../../api/modules/session'
import { useAssistantStore } from '../../../stores/assistant-store'
import { usePreferencesStore } from '../../../stores/preferences-store'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import { formatRelativeTime } from '../../utils/format'
import { useNewSession } from '../../composables/session/use-new-session'
import { useSessionDelete } from '../../composables/session/use-session-delete'
import AssistantItem from './assistant-tree/AssistantItem.vue'
import SessionItem from './assistant-tree/SessionItem.vue'
import SessionDeleteConfirm from './assistant-tree/SessionDeleteConfirm.vue'

const router = useRouter()
const assistants = useAssistantStore()
const preferences = usePreferencesStore()
const workspace = useWorkspaceStore()
const { creatingAssistantId, createError, startSession } = useNewSession()

const keyword = ref('')
const searching = ref(false)
const searchError = ref<string | null>(null)
const searchResult = ref<SessionSearchResult | null>(null)
const officialGroupExpanded = ref(true)
const customGroupExpanded = ref(true)
const RECENT_SESSION_LIMIT = 8
const searchSessionsForDelete = computed(() => searchResult.value?.sessions ?? [])
const sessionDelete = useSessionDelete(searchSessionsForDelete, RECENT_SESSION_LIMIT)
const emit = defineEmits<{
  createAssistant: []
  sessionContextMenu: [sessionId: string, x: number, y: number]
}>()
const inSearchMode = computed(() => keyword.value.trim().length > 0)
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, (next) => {
  if (searchTimer !== null) clearTimeout(searchTimer)
  const trimmed = next.trim()
  if (trimmed.length === 0) {
    searchResult.value = null
    searchError.value = null
    return
  }
  searchTimer = setTimeout(() => void runSearch(trimmed), 250)
})
async function runSearch(text: string): Promise<void> {
  searching.value = true
  searchError.value = null
  try {
    searchResult.value = await searchSessions(text)
  } catch (error) {
    searchResult.value = null
    searchError.value = apiErrorMessage(error)
  } finally {
    searching.value = false
  }
}
function openSession(session: ChatSessionSummary): void {
  void workspace.loadSession(session)
  void router.push({ name: 'workspace-session', params: { sessionId: session.sessionId } })
}
function onSessionContextMenu(event: MouseEvent, sessionId: string): void {
  emit('sessionContextMenu', sessionId, event.clientX, event.clientY)
}
function requestSessionDelete(sessionId: string): void {
  sessionDelete.request(sessionId)
}
defineExpose({ requestSessionDelete })
const activeSessionId = computed(() => workspace.activeSession?.sessionId ?? null)
</script>

<template>
  <aside class="tree" aria-label="dong虾与会话" @keydown.esc="sessionDelete.cancel">
    <div class="tree__search">
      <Search class="tree__search-icon" aria-hidden="true" />
      <input v-model="keyword" class="dc-input" type="search" placeholder="搜索dong虾或会话" aria-label="搜索" />
    </div>

    <div class="tree__body dc-scroll">
      <template v-if="inSearchMode">
        <p v-if="searching" class="tree__state dc-row"><span class="dc-spinner" aria-hidden="true" />搜索中</p>
        <p v-else-if="searchError" class="tree__state tree__state--error">{{ searchError }}</p>
        <template v-else-if="searchResult">
          <section v-if="searchResult.assistants.length > 0" class="tree__group">
            <h3 class="dc-section-label">dong虾</h3>
            <AssistantItem
              v-for="assistant in searchResult.assistants"
              :key="assistant.assistantId"
              :name="assistant.name"
              :avatar-url="assistant.avatarUrl"
              :expandable="false"
              :creating="creatingAssistantId === assistant.assistantId"
              @toggle="startSession(assistant.assistantId)"
              @create="startSession(assistant.assistantId)"
            />
          </section>
          <section v-if="searchResult.sessions.length > 0" class="tree__group">
            <h3 class="dc-section-label">会话 · {{ searchResult.sessions.length }}</h3>
            <SessionItem
              v-for="item in searchResult.sessions"
              :key="item.sessionId"
              :title="item.title"
              :subtitle="item.assistantName"
              :avatar-url="item.assistantAvatarUrl"
              :avatar-name="item.assistantName"
              :active="item.sessionId === activeSessionId"
              @open="openSession(item)"
              @remove="requestSessionDelete(item.sessionId)"
              @contextmenu="onSessionContextMenu($event, item.sessionId)"
            />
          </section>
          <p
            v-if="searchResult.assistants.length === 0 && searchResult.sessions.length === 0"
            class="tree__state"
          >
            没有匹配的dong虾或会话
          </p>
        </template>
      </template>

      <template v-else>
        <p v-if="createError" class="tree__state tree__state--error">
          新建对话失败：{{ createError }}
        </p>
        <p v-if="assistants.state === 'loading'" class="tree__state dc-row">
          <span class="dc-spinner" aria-hidden="true" />加载dong虾清单
        </p>
        <p v-else-if="assistants.state === 'error'" class="tree__state tree__state--error">
          dong虾清单加载失败：{{ assistants.errorMessage }}
          <button class="dc-button dc-button--text" type="button" @click="assistants.loadTree()">重试</button>
        </p>

        <p v-if="assistants.runningTasksState === 'error'" class="tree__state tree__state--error">
          进行中任务加载失败：{{ assistants.runningTasksErrorMessage }}
          <button class="dc-button dc-button--text" type="button" @click="assistants.loadRunningTasks()">重试</button>
        </p>

        <section v-if="assistants.runningTasks.length > 0" class="tree__group">
          <h3 class="dc-section-label">进行中 · {{ assistants.runningTaskCount }}</h3>
          <button
            v-for="task in assistants.runningTasks"
            :key="task.taskId"
            class="tree__row tree__row--session"
            type="button"
            @click="router.push({ name: 'workspace-session', params: { sessionId: task.sessionId } })"
          >
            <span class="dc-spinner" aria-hidden="true" />
            <span class="dc-grow tree__session">
              <span class="dc-truncate">{{ task.taskName }}</span>
              <span class="dc-hint dc-truncate">{{ task.assistantName }}</span>
            </span>
            <span v-if="task.originChannelLabel" class="dc-chip">{{ task.originChannelLabel }}</span>
          </button>
        </section>

        <p v-if="assistants.recentSessionsState === 'error'" class="tree__state tree__state--error">
          最近会话加载失败：{{ assistants.recentSessionsErrorMessage }}
          <button class="dc-button dc-button--text" type="button" @click="assistants.loadRecentSessions(RECENT_SESSION_LIMIT)">重试</button>
        </p>

        <section v-if="assistants.recentSessions.length > 0" class="tree__group">
          <h3 class="dc-section-label">最近</h3>
          <SessionItem
            v-for="item in assistants.recentSessions"
            :key="item.sessionId"
            :title="item.title"
            :subtitle="formatRelativeTime(item.lastActiveAt)"
            :avatar-url="item.assistantAvatarUrl"
            :avatar-name="item.assistantName"
            :active="item.sessionId === activeSessionId"
            @open="openSession(item)"
            @remove="requestSessionDelete(item.sessionId)"
            @contextmenu="onSessionContextMenu($event, item.sessionId)"
          />
        </section>

        <section class="tree__group">
          <button
            class="tree__group-toggle"
            type="button"
            :aria-expanded="officialGroupExpanded"
            aria-controls="official-assistant-group"
            @click="officialGroupExpanded = !officialGroupExpanded"
          >
            <span class="dc-section-label">官方dong虾</span>
            <component :is="officialGroupExpanded ? ArrowDown : ArrowRight" aria-hidden="true" />
          </button>
          <div v-show="officialGroupExpanded" id="official-assistant-group" class="tree__group-content">
            <p v-if="assistants.officialAssistants.length === 0 && assistants.state === 'ready'" class="dc-hint tree__note tree__note--group">
              接口返回空清单。
            </p>
            <template v-for="assistant in assistants.officialAssistants" :key="assistant.assistantId">
              <AssistantItem
                :name="assistant.name"
                :avatar-url="assistant.avatarUrl"
                :expanded="assistants.isExpanded(assistant.assistantId)"
                :enabled="assistant.enabled"
                :creating="creatingAssistantId === assistant.assistantId"
                @toggle="assistants.toggleExpanded(assistant.assistantId, preferences.assistantTreeAccordion)"
                @create="startSession(assistant.assistantId)"
              />
              <div v-if="assistants.isExpanded(assistant.assistantId)" class="tree__children">
                <p v-if="assistants.sessionStateOf(assistant.assistantId) === 'loading'" class="dc-hint tree__note">
                  正在加载会话…
                </p>
                <p v-else-if="assistants.sessionStateOf(assistant.assistantId) === 'error'" class="dc-hint dc-hint--danger tree__note">
                  会话加载失败：{{ assistants.sessionErrorOf(assistant.assistantId) }}
                  <button class="dc-button dc-button--text" type="button" @click="assistants.loadSessions(assistant.assistantId)">重试</button>
                </p>
                <SessionItem
                  v-for="item in assistants.sessionsOf(assistant.assistantId)"
                  :key="item.sessionId"
                  :title="item.title"
                  :subtitle="formatRelativeTime(item.lastActiveAt)"
                  :active="item.sessionId === activeSessionId"
                  child
                  @open="openSession(item)"
                  @remove="requestSessionDelete(item.sessionId)"
                  @contextmenu="onSessionContextMenu($event, item.sessionId)"
                />
                <p v-if="assistants.sessionStateOf(assistant.assistantId) === 'ready' && assistants.sessionsOf(assistant.assistantId).length === 0" class="dc-hint tree__note">
                  该dong虾还没有会话。
                </p>
              </div>
            </template>
          </div>
        </section>

        <section class="tree__group">
          <button
            class="tree__group-toggle"
            type="button"
            :aria-expanded="customGroupExpanded"
            aria-controls="custom-assistant-group"
            @click="customGroupExpanded = !customGroupExpanded"
          >
            <span class="dc-section-label">我的dong虾</span>
            <component :is="customGroupExpanded ? ArrowDown : ArrowRight" aria-hidden="true" />
          </button>
          <div v-show="customGroupExpanded" id="custom-assistant-group" class="tree__group-content">
            <template v-for="assistant in assistants.customAssistants" :key="assistant.assistantId">
              <AssistantItem
                :name="assistant.name"
                :avatar-url="assistant.avatarUrl"
                :expanded="assistants.isExpanded(assistant.assistantId)"
                :creating="creatingAssistantId === assistant.assistantId"
                @toggle="assistants.toggleExpanded(assistant.assistantId, preferences.assistantTreeAccordion)"
                @create="startSession(assistant.assistantId)"
              />
              <div v-if="assistants.isExpanded(assistant.assistantId)" class="tree__children">
                <p v-if="assistants.sessionStateOf(assistant.assistantId) === 'loading'" class="dc-hint tree__note">
                  正在加载会话…
                </p>
                <p v-else-if="assistants.sessionStateOf(assistant.assistantId) === 'error'" class="dc-hint dc-hint--danger tree__note">
                  会话加载失败：{{ assistants.sessionErrorOf(assistant.assistantId) }}
                  <button class="dc-button dc-button--text" type="button" @click="assistants.loadSessions(assistant.assistantId)">重试</button>
                </p>
                <SessionItem
                  v-for="item in assistants.sessionsOf(assistant.assistantId)"
                  :key="item.sessionId"
                  :title="item.title"
                  :subtitle="formatRelativeTime(item.lastActiveAt)"
                  :active="item.sessionId === activeSessionId"
                  child
                  @open="openSession(item)"
                  @remove="requestSessionDelete(item.sessionId)"
                  @contextmenu="onSessionContextMenu($event, item.sessionId)"
                />
                <p v-if="assistants.sessionStateOf(assistant.assistantId) === 'ready' && assistants.sessionsOf(assistant.assistantId).length === 0" class="dc-hint tree__note">
                  该dong虾还没有会话。
                </p>
              </div>
            </template>
            <button class="tree__create" type="button" @click="emit('createAssistant')">
              <Plus aria-hidden="true" /> 创建我的dong虾
            </button>
          </div>
        </section>
      </template>
    </div>

    <SessionDeleteConfirm
      v-if="sessionDelete.targetId.value"
      :title="sessionDelete.targetTitle.value"
      :deleting="sessionDelete.deleting.value"
      :error-message="sessionDelete.errorMessage.value"
      @cancel="sessionDelete.cancel"
      @confirm="sessionDelete.confirm"
    />
  </aside>
</template>

<style scoped src="./assistant-tree.css"></style>
