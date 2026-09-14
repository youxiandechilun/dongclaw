<script setup lang="ts">
/** 文件类型标记，使用统一线性图标。 */
import { computed } from 'vue'
import { DataAnalysis, Document, Files, Film, Memo, Monitor, Picture, Tickets } from '@element-plus/icons-vue'
import type { ResultFileKind } from '../../../api/contract/file'

const props = defineProps<{ readonly kind: ResultFileKind; readonly size?: number }>()

const labels: Record<ResultFileKind, string> = {
  WORD: 'DOC',
  EXCEL: 'XLS',
  PPT: 'PPT',
  PDF: 'PDF',
  IMAGE: 'IMG',
  VIDEO: 'VID',
  CODE: 'CODE',
  OTHER: 'FILE',
}


const icons = {
  WORD: Document,
  EXCEL: DataAnalysis,
  PPT: Tickets,
  PDF: Memo,
  IMAGE: Picture,
  VIDEO: Film,
  CODE: Monitor,
  OTHER: Files,
} as const

const label = computed(() => labels[props.kind])
const icon = computed(() => icons[props.kind])
const boxSize = computed(() => props.size ?? 32)
</script>

<template>
  <span
    class="file-glyph"
    :class="`file-glyph--${kind.toLowerCase()}`"
    :style="{ width: `${boxSize}px`, height: `${boxSize}px` }"
    :title="label"
  >
    <component :is="icon" aria-hidden="true" />
  </span>
</template>

<style scoped>
.file-glyph {
  display: inline-grid;
  flex: none;
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
  color: var(--dc-text-sub);
  place-items: center;
}

.file-glyph :deep(svg) {
  width: 56%;
  height: 56%;
}

.file-glyph--word,
.file-glyph--pdf { color: var(--dc-clay-strong); background: var(--dc-clay-weak); }

.file-glyph--excel { color: var(--dc-accent-strong); background: var(--dc-accent-weak); }

.file-glyph--ppt,
.file-glyph--image { color: var(--dc-brand-red); }

.file-glyph--code,
.file-glyph--video { color: var(--dc-brand-navy); }
</style>
