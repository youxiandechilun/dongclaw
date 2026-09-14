<script setup lang="ts">
/**
 * 删除会话资料。不可逆，需要用户确认。
 * 文件由 Windows 客户端从当前 U 盘会话资料目录删除。
 */
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { removeSessionMaterial } from '../../../api/modules/file'
import { useWorkspaceStore } from '../../../stores/workspace-store'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()

const sessionId = computed(() => String(route.params.sessionId))
const materialId = computed(() => String(route.params.materialId))
const material = computed(
  () => workspace.materials.find((item) => item.materialId === materialId.value) ?? null,
)

const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await removeSessionMaterial(sessionId.value, materialId.value)
    await workspace.loadMaterials(sessionId.value)
    router.back()
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="删除资料" tone="danger" :width="420" @close="router.back()">
    <p>确定删除「{{ material?.fileName ?? materialId }}」吗？</p>
    <p class="dc-hint dc-hint--danger">删除后这份资料不再参与本会话的任务，操作不可撤销。</p>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--danger" type="button" :disabled="submitting" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        删除
      </button>
    </template>
  </ModalShell>
</template>
