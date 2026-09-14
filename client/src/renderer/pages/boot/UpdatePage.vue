<script setup lang="ts">
/**
 * 版本更新。版本号、更新日志与下载地址全部来自接口，客户端不内置版本文案。
 * 强制更新时不提供跳过入口。
 * 目标接口 GET /api/client/v1/boot/version-check
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { ClientVersionCheck } from '../../../api/contract/boot'
import { apiErrorMessage } from '../../../api/core/errors'
import { bootEndpoints } from '../../../api/endpoints'
import { checkClientVersion } from '../../../api/modules/boot'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import RequestState from '../../components/shared/RequestState.vue'
import GateLayout from '../../layouts/GateLayout.vue'

const router = useRouter()
const check = ref<ClientVersionCheck | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

const forced = computed(() => check.value?.state === 'FORCED_UPDATE')

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    check.value = await checkClientVersion()
  } catch (error) {
    check.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function openDownload(): void {
  const url = check.value?.downloadUrl
  if (url) window.open(url, '_blank', 'noopener')
}

onMounted(() => void load())
</script>

<template>
  <GateLayout :title="forced ? '需要更新后才能继续' : '有新版本可用'" :width="520">
    <EndpointNotice method="GET" :endpoint="bootEndpoints.versionCheck" />

    <RequestState v-if="loading" state="loading" compact />
    <RequestState v-else-if="!check" state="error" :message="errorMessage" compact @retry="load" />

    <template v-else>
      <p class="dc-row update__versions">
        <span class="dc-chip">当前 {{ check.currentVersion }}</span>
        <span aria-hidden="true">→</span>
        <span class="dc-chip dc-chip--accent">{{ check.latestVersion ?? '—' }}</span>
      </p>

      <section v-if="check.changelog.length > 0" class="dc-stack">
        <h2 class="dc-section-label">更新内容</h2>
        <ul class="update__log">
          <li v-for="line in check.changelog" :key="line">· {{ line }}</li>
        </ul>
      </section>

      <section v-if="check.componentVersions.length > 0" class="dc-stack">
        <h2 class="dc-section-label">组件版本</h2>
        <ul class="update__components">
          <li v-for="component in check.componentVersions" :key="component.name" class="dc-hint">
            {{ component.name }} {{ component.version }}
          </li>
        </ul>
      </section>

      <button
        class="dc-button dc-button--primary dc-button--block"
        type="button"
        :disabled="!check.downloadUrl"
        @click="openDownload"
      >
        {{ check.downloadUrl ? '下载更新' : '接口未提供下载地址' }}
      </button>
      <button
        v-if="!forced"
        class="dc-button dc-button--text dc-button--block"
        type="button"
        @click="router.push({ name: 'boot-self-check' })"
      >
        稍后再说
      </button>
    </template>
  </GateLayout>
</template>

<style scoped>
.update__versions {
  justify-content: center;
}

.update__log,
.update__components {
  display: grid;
  gap: var(--dc-space-1);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-base);
}
</style>
