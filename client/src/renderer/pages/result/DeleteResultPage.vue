<script setup lang="ts">
/**
 * 删除成果文件。会从 U 盘上真实删除，不可恢复，需要用户确认。
 * 目标接口 DELETE /api/client/v1/results/{fileId}
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { ResultFile } from '../../../api/contract/file'
import { apiErrorMessage } from '../../../api/core/errors'
import { deleteResult, getResult } from '../../../api/modules/file'
import { useDeviceStore } from '../../../stores/device-store'
import ModalShell from '../../components/shared/ModalShell.vue'
import { formatBytes } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const device = useDeviceStore()

const fileId = computed(() => String(route.params.fileId))
const file = ref<ResultFile | null>(null)
const confirmed = ref(false)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  try {
    file.value = await getResult(fileId.value)
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  }
}

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await deleteResult({ fileId: fileId.value })
    /* 删除释放了 U 盘空间，刷新真实存储数据。 */
    void device.loadStorage()
    void router.replace({ name: 'result-library' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="删除成果文件" tone="danger" :width="440" @close="router.back()">
    <p v-if="file">确定删除「{{ file.fileName }}」吗？</p>
    <p v-if="file" class="dc-hint dc-mono">{{ file.localPath }}</p>
    <p class="dc-hint dc-hint--danger">
      文件会从 U 盘上真实删除，无法恢复。<template v-if="file">
        会释放 {{ formatBytes(file.sizeBytes) }} 空间。</template>
    </p>

    <label class="dc-check">
      <input v-model="confirmed" type="checkbox" />
      <span class="dc-hint">我确认删除这个文件</span>
    </label>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--danger" type="button" :disabled="!confirmed || submitting" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        删除
      </button>
    </template>
  </ModalShell>
</template>
