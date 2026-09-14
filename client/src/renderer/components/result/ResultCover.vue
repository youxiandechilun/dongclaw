<script setup lang="ts">
import { computed } from 'vue'
import type { ResultFile } from '../../../api/contract/file'
import FileTypeGlyph from '../shared/FileTypeGlyph.vue'

const props = defineProps<{ readonly file: ResultFile }>()

const contentUrl = computed(() => props.file.fileKind === 'IMAGE'
  ? window.dongclawDesktop?.portableResultContentUrl(props.file.fileId) ?? null
  : null)

const extension = computed(() => {
  const match = /\.([^.]+)$/.exec(props.file.fileName)
  return (match?.[1] ?? props.file.fileKind).toLocaleUpperCase('zh-CN')
})
</script>

<template>
  <div class="result-cover" :class="`result-cover--${file.fileKind.toLowerCase()}`">
    <img v-if="contentUrl" :src="contentUrl" :alt="`${file.fileName} 的图片封面`" loading="lazy" />
    <template v-else>
      <FileTypeGlyph :kind="file.fileKind" :size="54" />
      <span class="result-cover__extension">{{ extension }}</span>
    </template>
  </div>
</template>

<style scoped>
.result-cover {
  display: grid;
  width: 100%;
  height: 100%;
  overflow: hidden;
  align-content: center;
  justify-items: center;
  gap: var(--dc-space-2);
  background: var(--dc-surface-sub);
}

.result-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.result-cover__extension {
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
  font-weight: 700;
  letter-spacing: .08em;
}
</style>
