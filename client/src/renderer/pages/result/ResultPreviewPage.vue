<script setup lang="ts">
/**
 * 成果预览直接读取授权 U 盘。办公文档、PDF、图片、视频和文本均在客户端内查看。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { ResultFile, ResultPreview } from '../../../api/contract/file'
import { apiErrorMessage } from '../../../api/core/errors'
import { getResult, getResultPreview } from '../../../api/modules/file'
import FileTypeGlyph from '../../components/shared/FileTypeGlyph.vue'
import OfficeResultPreview from '../../components/result/OfficeResultPreview.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime } from '../../utils/format'

const route = useRoute()
const router = useRouter()

const fileId = computed(() => String(route.params.fileId))
const file = ref<ResultFile | null>(null)
const preview = ref<ResultPreview | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
/** 预览失败与文件信息失败要分开呈现：文件在，只是渲染不出来。 */
const previewError = ref<string | null>(null)
const actionError = ref<string | null>(null)
const contentUrl = computed(() => file.value
  ? window.dongclawDesktop?.portableResultContentUrl(file.value.fileId) ?? null
  : null)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  previewError.value = null
  try {
    file.value = await getResult(fileId.value)
  } catch (error) {
    file.value = null
    loadError.value = apiErrorMessage(error)
    loading.value = false
    return
  }
  try {
    preview.value = await getResultPreview(fileId.value)
  } catch (error) {
    preview.value = null
    previewError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function revealInFolder(): Promise<void> {
  const path = file.value?.localPath
  const desktop = window.dongclawDesktop
  if (!path) return
  if (!desktop) {
    actionError.value = '当前不在客户端环境中，无法打开所在文件夹。'
    return
  }
  actionError.value = null
  try {
    await desktop.revealPath(path)
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="preview">
    <PageHeader :title="file?.fileName ?? '成果预览'" :description="file ? `${file.assistantName} · ${file.sessionTitle}` : null">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'result-library' })">
          返回成果区
        </button>
        <button v-if="file" class="dc-button dc-button--outlined" type="button" @click="revealInFolder">
          打开所在文件夹
        </button>
        <button
          v-if="file"
          class="dc-button dc-button--primary"
          type="button"
          @click="router.push({ name: 'result-reference', params: { fileId } })"
        >
          引用到会话
        </button>
      </template>
    </PageHeader>

    <div class="preview__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!file" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <p class="dc-hint">
          {{ formatBytes(file.sizeBytes) }} · {{ formatDateTime(file.createdAt) }}
          <template v-if="file.durationSeconds !== null"> · 时长 {{ file.durationSeconds }} 秒</template>
        </p>
        <p class="dc-hint dc-mono">{{ file.localPath }}</p>

        <pre v-if="preview?.textContent" class="preview__text">{{ preview.textContent }}</pre>

        <OfficeResultPreview v-else-if="preview?.officePreview" :preview="preview.officePreview" />

        <div v-else-if="file.fileKind === 'PDF' && contentUrl" class="preview__pdf-wrap">
          <iframe class="preview__pdf" :src="contentUrl" :title="`${file.fileName} PDF 预览`" />
        </div>

        <figure v-else-if="file.fileKind === 'IMAGE' && contentUrl" class="preview__media">
          <img :src="contentUrl" :alt="file.fileName" />
        </figure>

        <figure v-else-if="file.fileKind === 'VIDEO' && contentUrl" class="preview__media">
          <video :src="contentUrl" controls preload="metadata">当前客户端无法播放这个视频格式。</video>
        </figure>

        <div v-else-if="preview && preview.pageImageUrls.length > 0" class="preview__pages">
          <img
            v-for="(url, index) in preview.pageImageUrls"
            :key="url"
            class="preview__page"
            :src="url"
            :alt="`第 ${index + 1} 页`"
          />
          <p class="dc-hint">共 {{ preview.pageCount }} 页</p>
        </div>

        <div v-else class="preview__fallback">
          <FileTypeGlyph :kind="file.fileKind" :size="64" />
          <p class="dc-hint">{{ previewError ?? '这个文件类型暂不支持在客户端内预览。' }}</p>
          <button class="dc-button dc-button--outlined" type="button" @click="revealInFolder">
            用系统程序打开所在文件夹
          </button>
        </div>

        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.preview {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.preview__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.preview__pages {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-3);
}

.preview__text {
  max-width: 960px;
  max-height: 64vh;
  overflow: auto;
  padding: var(--dc-space-5);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface);
  color: var(--dc-text);
  font: inherit;
  line-height: 1.7;
  white-space: pre-wrap;
}

.preview__page {
  max-width: min(900px, 100%);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface);
}

.preview__pdf-wrap {
  height: min(72vh, 920px);
  min-height: 520px;
  overflow: hidden;
  border: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
}

.preview__pdf { width: 100%; height: 100%; border: 0; }

.preview__media {
  display: grid;
  min-width: 0;
  justify-items: center;
  margin: 0;
}

.preview__media img,
.preview__media video {
  max-width: min(1120px, 100%);
  max-height: 72vh;
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
  object-fit: contain;
}

.preview__fallback {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-8) var(--dc-space-4);
  border: 1px dashed var(--dc-border);
  border-radius: var(--dc-radius);
  text-align: center;
}
</style>
