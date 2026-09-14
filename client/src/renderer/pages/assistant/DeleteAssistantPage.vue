<script setup lang="ts">
/**
 * 删除自定义 dong虾。不可逆操作，需用户输入完整名称确认（契约要求 confirmedName）。
 * 目标接口 DELETE /api/client/v1/assistants/custom/{assistantId}
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { assistantEndpoints } from '../../../api/endpoints'
import { deleteCustomAssistant, getCustomAssistant } from '../../../api/modules/assistant'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()
const assistants = useAssistantStore()

const assistantId = computed(() => String(route.params.assistantId))
const assistantName = ref<string | null>(null)
const typedName = ref('')
const loading = ref(true)
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

const nameMatches = computed(
  () => assistantName.value !== null && typedName.value.trim() === assistantName.value,
)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    const assistant = await getCustomAssistant(assistantId.value)
    assistantName.value = assistant.name
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  if (!nameMatches.value || assistantName.value === null) return
  submitting.value = true
  errorMessage.value = null
  try {
    await deleteCustomAssistant({ assistantId: assistantId.value, confirmedName: assistantName.value })
    await assistants.loadTree()
    void router.replace({ name: 'workspace' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <ModalShell title="删除这只 dong虾" tone="danger" :width="460" @close="router.back()">
    <EndpointNotice method="DELETE" :endpoint="assistantEndpoints.deleteCustom(assistantId)" />

    <p v-if="loading" class="dc-row"><span class="dc-spinner" aria-hidden="true" />正在读取信息</p>

    <template v-else-if="assistantName">
      <p class="dc-hint dc-hint--danger">
        删除后它的角色指令、已安装的 Skill 与全部历史会话都会移除，操作不可撤销。已生成的成果文件保留在成果区。
      </p>

      <label class="dc-field">
        <span class="dc-label">请输入名称「{{ assistantName }}」确认</span>
        <input v-model="typedName" class="dc-input" type="text" :placeholder="assistantName" />
      </label>
    </template>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button
        class="dc-button dc-button--danger"
        type="button"
        :disabled="!nameMatches || submitting"
        @click="submit"
      >
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        永久删除
      </button>
    </template>
  </ModalShell>
</template>
