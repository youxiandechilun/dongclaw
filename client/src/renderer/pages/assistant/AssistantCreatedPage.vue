<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { CustomAssistant } from '../../../api/contract/assistant'
import { apiErrorMessage } from '../../../api/core/errors'
import { getCustomAssistant } from '../../../api/modules/assistant'
import AssistantAvatar from '../../components/shared/AssistantAvatar.vue'
import RequestState from '../../components/shared/RequestState.vue'

const route = useRoute()
const router = useRouter()

const assistantId = computed(() => String(route.params.assistantId))
const assistant = ref<CustomAssistant | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    assistant.value = await getCustomAssistant(assistantId.value)
  } catch (error) {
    assistant.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="created">
    <RequestState v-if="loading" state="loading" />
    <RequestState v-else-if="!assistant" state="error" :message="errorMessage" @retry="load" />

    <section v-else class="created__card">
      <AssistantAvatar :url="assistant.avatarUrl" :name="assistant.name" :size="92" />
      <div class="created__copy">
        <p class="dc-chip dc-chip--accent">创建完成</p>
        <h1>{{ assistant.name }}</h1>
        <p>{{ assistant.roleSummary }}</p>
      </div>

      <div class="created__skill-note">
        <strong>{{ assistant.installedSkillCount > 0 ? `已安装 ${assistant.installedSkillCount} 个 Skill` : '还没有安装 Skill' }}</strong>
        <span>Skill 可以扩展这只dong虾处理文档、数据与专业任务的能力。</span>
      </div>

      <div class="created__actions">
        <button class="dc-button dc-button--outlined" type="button" @click="router.push({ name: 'workspace' })">
          返回工作台
        </button>
        <button class="dc-button dc-button--primary" type="button" @click="router.push({ name: 'skill-market' })">
          前往Skill大厅
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.created {
  display: grid;
  min-height: 0;
  padding: var(--dc-space-8);
  background: var(--dc-canvas);
  place-items: center;
}

.created__card {
  display: grid;
  width: min(100%, 560px);
  justify-items: center;
  gap: var(--dc-space-5);
  padding: var(--dc-space-8);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-lg);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow);
  text-align: center;
}

.created__copy { display: grid; justify-items: center; gap: var(--dc-space-2); }
.created__copy h1 { font-size: var(--dc-text-xl); }
.created__copy > p:last-child { color: var(--dc-text-sub); }

.created__skill-note {
  display: grid;
  width: 100%;
  gap: 2px;
  padding: var(--dc-space-4);
  border-radius: var(--dc-radius);
  background: var(--dc-accent-tint);
}

.created__skill-note span { color: var(--dc-text-sub); font-size: var(--dc-text-xs); }
.created__actions { display: flex; gap: var(--dc-space-2); }
</style>
