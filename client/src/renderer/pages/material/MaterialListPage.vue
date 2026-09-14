<script setup lang="ts">
/**
 * 会话资料区（产品第 6 章）。资料属于当前会话，不跨会话共享。
 *
 * 解析状态与进度由后端给出，客户端不推算。解析中的资料不能参与任务。
 * 文件由 Windows 客户端直接写入当前 U 盘，不经过云端占位接口。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { uploadSessionMaterial } from '../../../api/modules/file'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import FileTypeGlyph from '../../components/shared/FileTypeGlyph.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()

const sessionId = computed(() => String(route.params.sessionId))
const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref(false)
const actionError = ref<string | null>(null)

const parseStateText: Readonly<Record<string, string>> = {
  UPLOADING: '上传中',
  PARSING: '解析中',
  READY: '可用',
  FAILED: '解析失败',
}

async function onFileChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  uploading.value = true
  actionError.value = null
  try {
    await uploadSessionMaterial(sessionId.value, file, newIdempotencyKey())
    await workspace.loadMaterials(sessionId.value)
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    uploading.value = false
  }
}

watch(sessionId, (id) => void workspace.loadMaterials(id))
onMounted(() => void workspace.loadMaterials(sessionId.value))
</script>

<template>
  <div class="materials">
    <PageHeader title="会话资料" description="资料只在这个会话里可用，不会带到其他会话">
      <template #actions>
        <button class="dc-button dc-button--outlined" type="button" :disabled="uploading" @click="fileInput?.click()">
          <span v-if="uploading" class="dc-spinner" aria-hidden="true" />
          上传资料
        </button>
        <input ref="fileInput" class="materials__file" type="file" @change="onFileChange" />
      </template>
    </PageHeader>

    <div class="materials__body dc-scroll">
      <RequestState
        v-if="workspace.materials.length === 0"
        state="empty"
        empty-title="这个会话还没有资料"
        empty-description="上传的文件会作为这个会话的上下文，仅在你主动选择时参与任务。"
      />

      <ul v-else class="materials__list">
        <li v-for="material in workspace.materials" :key="material.materialId" class="materials__row">
          <FileTypeGlyph :kind="material.fileKind" :size="34" />
          <span class="materials__meta">
            <span class="dc-truncate">{{ material.fileName }}</span>
            <span class="dc-hint">
              {{ formatBytes(material.sizeBytes) }} · {{ formatDateTime(material.createdAt) }}
            </span>
            <span
              v-if="material.parseState !== 'READY'"
              class="dc-hint"
              :class="{ 'dc-hint--danger': material.parseState === 'FAILED' }"
            >
              {{ parseStateText[material.parseState] ?? material.parseState }}
              <template v-if="material.progressPercent !== null"> {{ material.progressPercent }}%</template>
              <template v-if="material.failureReason"> · {{ material.failureReason }}</template>
            </span>
          </span>
          <button
            class="dc-button dc-button--text"
            type="button"
            @click="router.push({ name: 'material-delete', params: { sessionId, materialId: material.materialId } })"
          >
            删除
          </button>
        </li>
      </ul>

      <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
    </div>
  </div>
</template>

<style scoped>
.materials {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.materials__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.materials__file {
  display: none;
}

.materials__list {
  display: grid;
  gap: var(--dc-space-2);
}

.materials__row {
  display: flex;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
}

.materials__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}
</style>
