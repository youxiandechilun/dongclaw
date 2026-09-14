<script setup lang="ts">
/**
 * 成果区（产品第 10 章）。列表、筛选、排序、分页由 U 盘本地成果服务处理。
 *
 * 成果文件实际存在 U 盘上，"打开所在文件夹"交给主进程。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Grid, List } from '@element-plus/icons-vue'
import type { PageResult } from '../../../api/contract/common'
import type { ResultFile, ResultFileKind } from '../../../api/contract/file'
import { apiErrorMessage } from '../../../api/core/errors'
import { getResults } from '../../../api/modules/file'
import { useAssistantStore } from '../../../stores/assistant-store'
import ResultCover from '../../components/result/ResultCover.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime, formatInteger } from '../../utils/format'

const router = useRouter()
const assistants = useAssistantStore()

const PAGE_SIZE = 24

const page = ref<PageResult<ResultFile> | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const actionError = ref<string | null>(null)

const keyword = ref('')
const fileKind = ref<ResultFileKind | ''>('')
const assistantId = ref('')
const sortBy = ref<'CREATED_AT' | 'FILE_NAME' | 'SIZE'>('CREATED_AT')
const sortDirection = ref<'ASC' | 'DESC'>('DESC')
const pageNo = ref(1)
const viewMode = ref<'grid' | 'list'>('grid')

const kinds: readonly ResultFileKind[] = ['WORD', 'EXCEL', 'PPT', 'PDF', 'IMAGE', 'VIDEO', 'CODE', 'OTHER']
const kindLabels: Readonly<Record<ResultFileKind, string>> = {
  WORD: 'Word 文档', EXCEL: 'Excel 表格', PPT: '演示文稿', PDF: 'PDF 文档',
  IMAGE: '图片', VIDEO: '视频', CODE: '文本与 Markdown', OTHER: '其他',
}
const totalPages = computed(() => page.value?.totalPages ?? 1)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    page.value = await getResults({
      pageNo: pageNo.value,
      pageSize: PAGE_SIZE,
      keyword: keyword.value.trim() === '' ? undefined : keyword.value.trim(),
      fileKind: fileKind.value === '' ? undefined : fileKind.value,
      assistantId: assistantId.value === '' ? undefined : assistantId.value,
      sortBy: sortBy.value,
      sortDirection: sortDirection.value,
    })
  } catch (error) {
    page.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

/** 打开所在目录由主进程完成，渲染进程不直接触碰文件系统。 */
async function revealInFolder(localPath: string): Promise<void> {
  const desktop = window.dongclawDesktop
  if (!desktop) {
    actionError.value = '当前不在客户端环境中，无法打开所在文件夹。'
    return
  }
  actionError.value = null
  try {
    await desktop.revealPath(localPath)
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  }
}

let debounce: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (debounce !== null) clearTimeout(debounce)
  debounce = setTimeout(() => {
    pageNo.value = 1
    void load()
  }, 300)
})

watch([fileKind, assistantId, sortBy, sortDirection], () => {
  pageNo.value = 1
  void load()
})

watch(pageNo, () => void load())

onMounted(() => {
  if (assistants.state === 'idle') void assistants.loadTree()
  void load()
})
</script>

<template>
  <div class="results">
    <PageHeader title="成果" description="所有产出都保存在这块 U 盘上">
      <template #actions>
        <div class="results__view-toggle" aria-label="成果视图">
          <button
            class="dc-button dc-button--icon"
            :class="{ 'results__view-active': viewMode === 'grid' }"
            type="button"
            title="网格视图"
            aria-label="网格视图"
            @click="viewMode = 'grid'"
          >
            <Grid aria-hidden="true" />
          </button>
          <button
            class="dc-button dc-button--icon"
            :class="{ 'results__view-active': viewMode === 'list' }"
            type="button"
            title="列表视图"
            aria-label="列表视图"
            @click="viewMode = 'list'"
          >
            <List aria-hidden="true" />
          </button>
        </div>
      </template>
    </PageHeader>

    <div class="results__filters">
      <input v-model="keyword" class="dc-input results__search" type="search" placeholder="搜索文件名" />
      <select v-model="fileKind" class="dc-input results__select">
        <option value="">全部类型</option>
        <option v-for="kind in kinds" :key="kind" :value="kind">{{ kindLabels[kind] }}</option>
      </select>
      <select v-model="assistantId" class="dc-input results__select">
        <option value="">全部 dong虾</option>
        <option
          v-for="assistant in [...assistants.officialAssistants, ...assistants.customAssistants]"
          :key="assistant.assistantId"
          :value="assistant.assistantId"
        >
          {{ assistant.name }}
        </option>
      </select>
      <select v-model="sortBy" class="dc-input results__select">
        <option value="CREATED_AT">按时间</option>
        <option value="FILE_NAME">按名称</option>
        <option value="SIZE">按大小</option>
      </select>
      <button
        class="dc-button dc-button--text"
        type="button"
        @click="sortDirection = sortDirection === 'DESC' ? 'ASC' : 'DESC'"
      >
        {{ sortDirection === 'DESC' ? '降序' : '升序' }}
      </button>
    </div>

    <div class="results__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!page" state="error" :message="errorMessage" @retry="load" />
      <RequestState
        v-else-if="page.items.length === 0"
        state="empty"
        empty-title="还没有成果"
        empty-description="任务完成后产出的文件会出现在这里。"
      />

      <template v-else>
        <ul class="results__grid" :class="{ 'results__grid--list': viewMode === 'list' }">
          <li v-for="file in page.items" :key="file.fileId" class="results__card">
            <button
              class="results__thumb"
              type="button"
              @click="router.push({ name: 'result-preview', params: { fileId: file.fileId } })"
            >
              <ResultCover :file="file" />
            </button>

            <div class="results__meta">
              <p class="dc-truncate results__name">{{ file.fileName }}</p>
              <p class="dc-hint">{{ formatBytes(file.sizeBytes) }} · {{ formatDateTime(file.createdAt) }}</p>
              <p class="dc-hint dc-truncate">{{ file.assistantName }} · {{ file.sessionTitle }}</p>
              <p v-if="file.consumedPoints" class="dc-hint">消耗 {{ formatInteger(file.consumedPoints) }} 积分</p>
            </div>

            <div class="results__actions">
              <button class="dc-button dc-button--text" type="button" @click="revealInFolder(file.localPath)">
                打开所在文件夹
              </button>
              <button
                class="dc-button dc-button--text"
                type="button"
                @click="router.push({ name: 'result-reference', params: { fileId: file.fileId } })"
              >
                引用到会话
              </button>
              <button
                class="dc-button dc-button--text"
                type="button"
                @click="router.push({ name: 'result-delete', params: { fileId: file.fileId } })"
              >
                删除
              </button>
            </div>
          </li>
        </ul>

        <div v-if="totalPages > 1" class="dc-row results__pager">
          <button class="dc-button dc-button--text" type="button" :disabled="pageNo <= 1" @click="pageNo -= 1">
            上一页
          </button>
          <span class="dc-hint">{{ pageNo }} / {{ totalPages }}</span>
          <button
            class="dc-button dc-button--text"
            type="button"
            :disabled="pageNo >= totalPages"
            @click="pageNo += 1"
          >
            下一页
          </button>
        </div>

        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped src="./result-library.css"></style>
