<script setup lang="ts">
/**
 * 选头像步骤。头像来自服务端头像库，客户端不打包头像资源。
 * 目标接口 GET /api/client/v1/avatars/library
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { AvatarLibrary } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { avatarEndpoints } from '../../../api/endpoints'
import { getAvatarLibrary } from '../../../api/modules/avatar'
import { useAssistantStore } from '../../../stores/assistant-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import WizardStepper from '../../components/shared/WizardStepper.vue'

const router = useRouter()
const assistants = useAssistantStore()

const library = ref<AvatarLibrary | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const selectedId = ref<string | null>(assistants.wizardDraftAvatarResourceId)

const canContinue = computed(() => selectedId.value !== null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    library.value = await getAvatarLibrary()
  } catch (error) {
    library.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function next(): void {
  assistants.setWizardDraftAvatar(selectedId.value)
  void router.push({ name: 'assistant-create-summary' })
}

onMounted(() => void load())
</script>

<template>
  <div class="avatar-step">
    <PageHeader title="挑一个头像" description="头像清单由服务端下发" />
    <WizardStepper :active="3" />

    <div class="avatar-step__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="avatarEndpoints.library" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!library" state="error" :message="errorMessage" @retry="load" />
      <RequestState
        v-else-if="library.resources.length === 0"
        state="empty"
        empty-title="头像库为空"
        empty-description="接口未返回可选头像，没有使用本地内置图片补齐。"
      />

      <template v-else>
        <section class="dc-stack">
          <div class="avatar-step__grid">
            <button
              v-for="resource in library.resources"
              :key="resource.resourceId"
              class="avatar-step__item"
              :class="{ 'avatar-step__item--active': selectedId === resource.resourceId }"
              type="button"
              :title="resource.label"
              @click="selectedId = resource.resourceId"
            >
              <img :src="resource.url" :alt="resource.label" />
            </button>
          </div>
        </section>
      </template>
    </div>

    <footer class="avatar-step__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'assistant-create-name' })">
        上一步
      </button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canContinue" @click="next">
        下一步
      </button>
    </footer>
  </div>
</template>

<style scoped>
.avatar-step {
  display: grid;
  min-height: 0;
  grid-template-rows: auto auto minmax(0, 1fr) auto;
}

.avatar-step__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.avatar-step__grid {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: repeat(auto-fill, minmax(72px, 1fr));
}

.avatar-step__item {
  overflow: hidden;
  aspect-ratio: 1;
  padding: 0;
  border: 2px solid transparent;
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  cursor: pointer;
}

.avatar-step__item--active {
  border-color: var(--dc-accent);
}

.avatar-step__item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-step__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
