<script setup lang="ts">
/**
 * 输入区：文本、资料附加、发送。
 *
 * 资料只属于当前会话（产品第 6 章），组件不缓存跨会话的选择。
 * 离线时禁用发送并说明原因，不把消息排进假队列。
 */
import { computed, ref, watch } from 'vue'
import { Close, Plus, Promotion } from '@element-plus/icons-vue'
import type { SessionMaterial } from '../../../api/contract/file'
import type { SessionContextStatus } from '../../../api/contract/session'
import FileTypeGlyph from '../shared/FileTypeGlyph.vue'
import ContextCapacityControl from './ContextCapacityControl.vue'
import { formatBytes } from '../../utils/format'

const props = withDefaults(
  defineProps<{
    readonly materials: readonly SessionMaterial[]
    readonly sending: boolean
    readonly disabledReason?: string | null
    readonly sessionId: string
    readonly contextStatus: SessionContextStatus | null
    readonly contextLoading: boolean
    readonly contextCompacting: boolean
    readonly contextErrorMessage: string | null
  }>(),
  { disabledReason: null },
)

const emit = defineEmits<{
  send: [content: string, materialIds: readonly string[]]
  upload: [file: File]
  removeMaterial: [materialId: string]
  compactContext: []
  retryContext: []
}>()

const text = ref('')
const selectedMaterialIds = ref<readonly string[]>([])
const fileInput = ref<HTMLInputElement | null>(null)

/** 切换会话时清空草稿与资料选择，避免把上一会话内容带进新会话。 */
watch(
  () => props.sessionId,
  () => {
    text.value = ''
    selectedMaterialIds.value = []
  },
)

const canSend = computed(
  () => text.value.trim().length > 0 && !props.sending && props.disabledReason === null,
)

function toggleMaterial(materialId: string): void {
  selectedMaterialIds.value = selectedMaterialIds.value.includes(materialId)
    ? selectedMaterialIds.value.filter((id) => id !== materialId)
    : [...selectedMaterialIds.value, materialId]
}

function submit(): void {
  if (!canSend.value) return
  const content = text.value.trim()
  if (['/compact', '/compect', '/压缩'].includes(content.toLowerCase())) {
    emit('compactContext')
    text.value = ''
    return
  }
  emit('send', content, selectedMaterialIds.value)
  text.value = ''
  selectedMaterialIds.value = []
}

function addFile(file: File): void {
  emit('upload', file)
}

function onFileChange(event: Event): void {
  const input = event.target as HTMLInputElement
  for (const file of [...(input.files ?? [])]) addFile(file)
  input.value = ''
}


function onPaste(event: ClipboardEvent): void {
  const images = [...(event.clipboardData?.files ?? [])].filter((file) => file.type.startsWith('image/'))
  if (images.length === 0) return
  event.preventDefault()
  const pastedAt = Date.now()
  images.forEach((image, index) => {
    const extension = image.type.split('/')[1]?.replace('jpeg', 'jpg') || 'png'
    const suffix = images.length === 1 ? '' : `-${index + 1}`
    addFile(new File([image], `粘贴图片-${pastedAt}${suffix}.${extension}`, { type: image.type }))
  })
}

watch(
  () => props.materials.map((material) => material.materialId),
  (current, previous) => {
    const added = current.filter((id) => !previous?.includes(id))
    if (added.length > 0) selectedMaterialIds.value = [...new Set([...selectedMaterialIds.value, ...added])]
  },
  { immediate: true },
)
</script>

<template>
  <div class="composer">
    <ul v-if="materials.length > 0" class="composer__materials">
      <li v-for="material in materials" :key="material.materialId">
        <label
          class="composer__material"
          :class="{ 'composer__material--active': selectedMaterialIds.includes(material.materialId) }"
        >
          <input
            type="checkbox"
            :aria-label="`把${material.fileName}加入下一条消息`"
            :checked="selectedMaterialIds.includes(material.materialId)"
            @change="toggleMaterial(material.materialId)"
          />
          <FileTypeGlyph :kind="material.fileKind" :size="22" />
          <span class="composer__material-body">
            <span class="dc-truncate">{{ material.fileName }}</span>
            <span class="dc-hint">{{ formatBytes(material.sizeBytes) }}</span>
          </span>
          <button
            class="dc-button dc-button--icon"
            type="button"
            aria-label="移除资料"
            @click.prevent="emit('removeMaterial', material.materialId)"
          >
            <Close class="composer__icon" aria-hidden="true" />
          </button>
        </label>
      </li>
    </ul>

    <div class="composer__input">
      <button class="dc-button dc-button--icon" type="button" aria-label="添加资料" @click="fileInput?.click()">
        <Plus class="composer__icon" aria-hidden="true" />
      </button>
      <input
        ref="fileInput"
        class="composer__file"
        type="file"
        multiple
        accept="image/*,audio/*,video/*,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.pdf,.txt,.md"
        @change="onFileChange"
      />
      <textarea
        v-model="text"
        class="dc-input composer__text"
        rows="1"
        placeholder="描述你要做的事，回车发送"
        :disabled="disabledReason !== null"
        @keydown.enter.exact.prevent="submit"
        @paste="onPaste"
      />
      <ContextCapacityControl
        :status="contextStatus"
        :loading="contextLoading"
        :compacting="contextCompacting"
        :error-message="contextErrorMessage"
        @compact="emit('compactContext')"
        @retry="emit('retryContext')"
      />
      <button
        class="dc-button dc-button--primary composer__send"
        type="button"
        :disabled="!canSend"
        aria-label="发送消息"
        @click="submit"
      >
        <span v-if="sending" class="dc-spinner" aria-hidden="true" />
        <Promotion v-else class="composer__icon" aria-hidden="true" />
      </button>
    </div>

    <p v-if="disabledReason" class="dc-hint dc-hint--clay">{{ disabledReason }}</p>
  </div>
</template>

<style scoped>
.composer {
  display: grid;
  gap: var(--dc-space-2);
  justify-items: center;
  padding: var(--dc-space-3) max(var(--dc-space-6), calc((100% - 920px) / 2)) clamp(28px, 4vh, 48px);
  background: var(--dc-surface);
}

.composer__materials {
  display: flex;
  width: 100%;
  max-width: 920px;
  flex-wrap: wrap;
  gap: var(--dc-space-2);
}

.composer__material {
  display: flex;
  max-width: 260px;
  align-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-1) var(--dc-space-2);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
  cursor: pointer;
}

.composer__material--active {
  border-color: var(--dc-accent);
  background: var(--dc-accent-weak);
}

.composer__material-body {
  display: grid;
  min-width: 0;
  gap: 1px;
  font-size: var(--dc-text-sm);
}

.composer__input {
  display: flex;
  width: 100%;
  max-width: 920px;
  min-height: 62px;
  align-items: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-2);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-lg);
  background: var(--dc-surface);
  box-shadow: 0 10px 30px rgb(31 41 55 / 8%);
}

.composer__text {
  min-height: 40px;
  max-height: 140px;
  padding: 9px var(--dc-space-2);
  border: 0;
  background: transparent;
  box-shadow: none;
  flex: 1;
  resize: vertical;
}

.composer__text:hover:not(:disabled),
.composer__text:focus {
  border: 0;
  background: transparent;
  box-shadow: none;
}

.composer__file {
  display: none;
}

.composer__icon {
  width: 17px;
  height: 17px;
}

.composer__send {
  width: 38px;
  min-width: 38px;
  height: 38px;
  padding: 0;
  border-radius: 50%;
}

.composer > .dc-hint {
  width: 100%;
  max-width: 920px;
}
</style>
