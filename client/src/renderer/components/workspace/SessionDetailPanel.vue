<script setup lang="ts">
import { useRouter } from 'vue-router'
import { Close, FolderOpened, List } from '@element-plus/icons-vue'
import type { SessionMaterial } from '../../../api/contract/file'
import type { TaskDetail } from '../../../api/contract/task'
import { formatBytes } from '../../utils/format'
import FileTypeGlyph from '../shared/FileTypeGlyph.vue'

const props = defineProps<{
  readonly sessionId: string
  readonly task: TaskDetail | null
  readonly materials: readonly SessionMaterial[]
}>()

const emit = defineEmits<{ close: [] }>()
const router = useRouter()
</script>

<template>
  <aside class="detail" aria-label="会话详情">
    <header class="detail__head">
      <strong>会话详情</strong>
      <button class="dc-button dc-button--icon" type="button" aria-label="收起详情" @click="emit('close')">
        <Close aria-hidden="true" />
      </button>
    </header>

    <div class="detail__body dc-scroll">
      <section class="detail__section">
        <div class="detail__title"><List aria-hidden="true" /><strong>本次任务</strong></div>
        <div v-if="props.task" class="detail__card">
          <p>{{ props.task.taskName }}</p>
          <p class="dc-hint">状态：{{ props.task.status }}</p>
          <p class="dc-hint">步骤：{{ props.task.steps.length }}</p>
          <p v-if="props.task.failureReason" class="dc-hint dc-hint--danger">{{ props.task.failureReason }}</p>
        </div>
        <p v-else class="detail__empty">当前会话暂无进行中的任务</p>
      </section>

      <section class="detail__section">
        <div class="detail__title"><FolderOpened aria-hidden="true" /><strong>会话资料</strong></div>
        <ul v-if="props.materials.length > 0" class="detail__files">
          <li v-for="material in props.materials" :key="material.materialId">
            <FileTypeGlyph :kind="material.fileKind" :size="26" />
            <span class="detail__file-meta">
              <span class="dc-truncate">{{ material.fileName }}</span>
              <span class="dc-hint">{{ formatBytes(material.sizeBytes) }} · {{ material.parseState }}</span>
            </span>
          </li>
        </ul>
        <p v-else class="detail__empty">暂无相关资料</p>
        <button
          class="dc-button dc-button--text"
          type="button"
          @click="router.push({ name: 'material-list', params: { sessionId: props.sessionId } })"
        >
          管理会话资料
        </button>
      </section>
    </div>
  </aside>
</template>

<style scoped>
.detail {
  display: grid;
  min-height: 0;
  border-left: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
  grid-template-rows: auto minmax(0, 1fr);
}

.detail__head {
  display: flex;
  min-height: 64px;
  align-items: center;
  justify-content: space-between;
  padding: var(--dc-space-3) var(--dc-space-4);
  border-bottom: 1px solid var(--dc-border);
}

.detail__head svg { width: 16px; height: 16px; }
.detail__body { display: grid; align-content: start; gap: var(--dc-space-6); padding: var(--dc-space-4); }
.detail__section { display: grid; gap: var(--dc-space-3); }
.detail__title { display: flex; align-items: center; gap: var(--dc-space-2); }
.detail__title svg { width: 17px; height: 17px; color: var(--dc-accent-strong); }

.detail__card,
.detail__empty {
  display: grid;
  gap: 2px;
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface);
}

.detail__empty { color: var(--dc-text-sub); font-size: var(--dc-text-xs); }
.detail__files { display: grid; border: 1px solid var(--dc-border); border-radius: var(--dc-radius-sm); background: var(--dc-surface); }
.detail__files li { display: flex; min-width: 0; align-items: center; gap: var(--dc-space-2); padding: var(--dc-space-3); border-bottom: 1px solid var(--dc-border); }
.detail__files li:last-child { border-bottom: 0; }
.detail__file-meta { display: grid; min-width: 0; flex: 1; gap: 1px; }
</style>
