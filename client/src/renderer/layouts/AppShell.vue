<script setup lang="ts">
/**
 * 主界面三栏骨架：品牌功能栏 + 助手面板 + 内容区。
 * 开发预览使用悬浮标记，网络状态集中到底部状态条，均不挤占内容高度。
 */
import { onMounted, onUnmounted, ref } from 'vue'
import { RouterView, useRouter } from 'vue-router'
import { useAssistantStore } from '../../stores/assistant-store'
import { useConnectionStore } from '../../stores/connection-store'
import { useDeviceStore } from '../../stores/device-store'
import { usePointsStore } from '../../stores/points-store'
import { usePreferencesStore } from '../../stores/preferences-store'
import AssistantTree from '../components/shell/AssistantTree.vue'
import DevelopmentSessionBanner from '../components/shell/DevelopmentSessionBanner.vue'
import FunctionRail from '../components/shell/FunctionRail.vue'
import StatusStrip from '../components/shell/StatusStrip.vue'

const router = useRouter()
const assistants = useAssistantStore()
const connection = useConnectionStore()
const device = useDeviceStore()
const points = usePointsStore()
const preferences = usePreferencesStore()

const RECENT_SESSION_LIMIT = 8

const sessionMenu = ref<{ readonly sessionId: string; readonly x: number; readonly y: number } | null>(null)
const assistantTree = ref<InstanceType<typeof AssistantTree> | null>(null)

function requestMenuSessionDelete(): void {
  const sessionId = sessionMenu.value?.sessionId
  sessionMenu.value = null
  if (sessionId) assistantTree.value?.requestSessionDelete(sessionId)
}

function handleOnline(): void {
  connection.setNetworkOnline(true)
  void refreshAll()
}

function handleOffline(): void {
  connection.setNetworkOnline(false)
}

async function refreshAll(): Promise<void> {
  await Promise.all([
    preferences.load(),
    assistants.loadTree(),
    assistants.loadRunningTasks(),
    assistants.loadRecentSessions(RECENT_SESSION_LIMIT),
    points.loadBalance(),
    device.loadStorage(),
    device.loadAuthorization(),
    device.loadSafeExitPrecheck(),
    device.refreshWriteState(),
  ])
}

onMounted(() => {
  window.addEventListener('online', handleOnline)
  window.addEventListener('offline', handleOffline)
  void refreshAll()
})

onUnmounted(() => {
  window.removeEventListener('online', handleOnline)
  window.removeEventListener('offline', handleOffline)
})
</script>

<template>
  <div class="shell" @click="sessionMenu = null">
    <DevelopmentSessionBanner />

    <div class="shell__main">
      <FunctionRail @open-device-status="router.push({ name: 'device-management' })" />
      <AssistantTree
        ref="assistantTree"
        @create-assistant="router.push({ name: 'assistant-create' })"
        @session-context-menu="(sessionId, x, y) => (sessionMenu = { sessionId, x, y })"
      />
      <main class="shell__content">
        <RouterView />
      </main>
    </div>

    <StatusStrip @safe-exit="router.push({ name: 'safe-exit' })" />

    <ul
      v-if="sessionMenu"
      class="shell__menu"
      :style="{ left: `${sessionMenu.x}px`, top: `${sessionMenu.y}px` }"
      @click.stop
    >
      <li><button class="shell__menu-item" type="button" @click="router.push({ name: 'session-rename', params: { sessionId: sessionMenu.sessionId } })">重命名</button></li>
      <li><button class="shell__menu-item" type="button" @click="router.push({ name: 'session-export', params: { sessionId: sessionMenu.sessionId } })">导出</button></li>
      <li><button class="shell__menu-item shell__menu-item--danger" type="button" @click="requestMenuSessionDelete">删除</button></li>
    </ul>
  </div>
</template>

<style scoped>
.shell {
  display: grid;
  height: 100%;
  overflow: hidden;
  background: var(--dc-canvas);
  grid-template-rows: minmax(0, 1fr) auto;
}

.shell__main {
  display: flex;
  min-height: 0;
}

.shell__content {
  position: relative;
  display: flex;
  overflow: hidden;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  border: 0;
  border-radius: 0;
  background: var(--dc-surface);
  box-shadow: none;
}

.shell__menu {
  position: fixed;
  z-index: 50;
  min-width: 140px;
  padding: var(--dc-space-1);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow-lg);
}

.shell__menu-item {
  width: 100%;
  padding: var(--dc-space-2) var(--dc-space-3);
  border: 0;
  border-radius: var(--dc-radius-xs);
  background: transparent;
  font-size: var(--dc-text-base);
  text-align: left;
  cursor: pointer;
}

.shell__menu-item:hover {
  background: var(--dc-hover);
}

.shell__menu-item--danger {
  color: var(--dc-danger);
}
</style>
