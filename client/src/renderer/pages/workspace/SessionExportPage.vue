<script setup lang="ts">
/**
 * 导出会话。云端提供会话数据，Windows 主进程只把 Markdown 写入当前 U 盘。
 */
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { exportSession } from '../../../api/modules/session'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()

const sessionId = computed(() => String(route.params.sessionId))
const exporting = ref(false)
const exportedPath = ref<string | null>(null)
const errorMessage = ref<string | null>(null)

async function runExport(): Promise<void> {
  exporting.value = true
  errorMessage.value = null
  try {
    const result = await exportSession(sessionId.value)
    exportedPath.value = result.localPath
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    exporting.value = false
  }
}

async function reveal(): Promise<void> {
  const path = exportedPath.value
  const desktop = window.dongclawDesktop
  if (!path || !desktop) return
  try {
    await desktop.revealPath(path)
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  }
}
</script>

<template>
  <ModalShell title="导出会话" subtitle="导出内容会写入 U 盘" :width="460" @close="router.back()">
    <p v-if="!exportedPath" class="dc-hint">导出会把这个会话的消息写入当前 U 盘的 dongclaw-data\exports 目录。</p>

    <div v-else class="dc-card dc-card--flat">
      <p class="dc-panel-title">导出完成</p>
      <p class="dc-hint dc-mono">{{ exportedPath }}</p>
      <button class="dc-button dc-button--text" type="button" @click="reveal">在文件夹中显示</button>
    </div>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">
        {{ exportedPath ? '关闭' : '取消' }}
      </button>
      <button
        v-if="!exportedPath"
        class="dc-button dc-button--primary"
        type="button"
        :disabled="exporting"
        @click="runExport"
      >
        <span v-if="exporting" class="dc-spinner" aria-hidden="true" />
        开始导出
      </button>
    </template>
  </ModalShell>
</template>
