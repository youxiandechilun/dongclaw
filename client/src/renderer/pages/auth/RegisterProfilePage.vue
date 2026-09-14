<script setup lang="ts">
/**
 * 注册资料补充。头像来自服务端头像库，客户端不打包头像资源。
 * 目标接口 POST /api/client/v1/auth/registration/profile
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { AvatarLibrary } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { authEndpoints, avatarEndpoints } from '../../../api/endpoints'
import { completeRegistration } from '../../../api/modules/auth'
import { getAvatarLibrary } from '../../../api/modules/avatar'
import { useSessionStore } from '../../../stores/session-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import GateLayout from '../../layouts/GateLayout.vue'

const router = useRouter()
const session = useSessionStore()

const nickname = ref('')
const selectedAvatarId = ref<string | null>(null)
const library = ref<AvatarLibrary | null>(null)
const libraryError = ref<string | null>(null)
const submitting = ref(false)
const formError = ref<string | null>(null)

const canSubmit = computed(() => nickname.value.trim().length > 0 && !submitting.value)

async function loadLibrary(): Promise<void> {
  libraryError.value = null
  try {
    library.value = await getAvatarLibrary()
  } catch (error) {
    library.value = null
    libraryError.value = apiErrorMessage(error)
  }
}

async function submit(): Promise<void> {
  submitting.value = true
  formError.value = null
  try {
    const profile = await completeRegistration({
      nickname: nickname.value.trim(),
      avatarResourceId: selectedAvatarId.value,
    })
    session.updateProfile(profile)
    void router.replace({ name: 'workspace' })
  } catch (error) {
    formError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => void loadLibrary())
</script>

<template>
  <GateLayout title="完善资料" subtitle="设置昵称与头像后即可开始使用" :width="520">
    <EndpointNotice method="POST" :endpoint="authEndpoints.completeRegistration" />

    <label class="dc-field">
      <span class="dc-label">昵称</span>
      <input v-model="nickname" class="dc-input" type="text" placeholder="请输入昵称" maxlength="24" />
    </label>

    <section class="dc-stack">
      <div class="dc-row">
        <h2 class="dc-section-label dc-grow">选择头像</h2>
        <EndpointNotice method="GET" :endpoint="avatarEndpoints.library" />
      </div>
      <p v-if="libraryError" class="dc-hint dc-hint--danger">头像库获取失败：{{ libraryError }}</p>
      <p v-else-if="!library" class="dc-row"><span class="dc-spinner" aria-hidden="true" />正在加载头像库</p>
      <template v-else>
        <div class="dc-stack">
          <div class="avatar-grid">
            <button
              v-for="resource in library.resources"
              :key="resource.resourceId"
              class="avatar-grid__item"
              :class="{ 'avatar-grid__item--active': selectedAvatarId === resource.resourceId }"
              type="button"
              :title="resource.label"
              @click="selectedAvatarId = resource.resourceId"
            >
              <img :src="resource.url" :alt="resource.label" />
            </button>
          </div>
        </div>
        <p v-if="library.resources.length === 0" class="dc-hint">头像库为空，接口未返回可选头像。</p>
      </template>
    </section>

    <p v-if="formError" class="dc-hint dc-hint--danger">{{ formError }}</p>

    <button class="dc-button dc-button--primary dc-button--block" type="button" :disabled="!canSubmit" @click="submit">
      <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
      保存并继续
    </button>
  </GateLayout>
</template>

<style scoped>
.avatar-grid {
  display: grid;
  gap: var(--dc-space-2);
  grid-template-columns: repeat(auto-fill, minmax(56px, 1fr));
}

.avatar-grid__item {
  overflow: hidden;
  aspect-ratio: 1;
  padding: 0;
  border: 2px solid transparent;
  border-radius: var(--dc-radius-sm);
  background: var(--dc-surface-sub);
  cursor: pointer;
}

.avatar-grid__item--active {
  border-color: var(--dc-accent);
}

.avatar-grid__item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
