<script setup lang="ts">
/**
 * 关于与版本（产品第 12 章）。版本号、组件版本、更新日志全部来自服务端。
 * 目标接口 GET /api/client/v1/boot/version-check
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { Announcement, ClientVersionCheck } from '../../../api/contract/boot'
import { apiErrorMessage } from '../../../api/core/errors'
import { bootEndpoints } from '../../../api/endpoints'
import { checkClientVersion, getAnnouncements } from '../../../api/modules/boot'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import BrandLogo from '../../components/shared/BrandLogo.vue'
import NoticeBar from '../../components/shared/NoticeBar.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime } from '../../utils/format'

const router = useRouter()

const version = ref<ClientVersionCheck | null>(null)
const announcements = ref<readonly Announcement[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const announcementError = ref<string | null>(null)

const stateText: Readonly<Record<string, string>> = {
  UP_TO_DATE: '已是最新版本',
  UPDATE_AVAILABLE: '有新版本可用',
  FORCED_UPDATE: '需要更新后才能继续使用',
}

/** 下载地址由服务端下发，客户端不拼安装包 URL。 */
function openDownload(): void {
  const url = version.value?.downloadUrl
  if (url) window.open(url, '_blank', 'noreferrer')
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  announcementError.value = null
  try {
    version.value = await checkClientVersion()
  } catch (error) {
    version.value = null
    loadError.value = apiErrorMessage(error)
    loading.value = false
    return
  }
  try {
    announcements.value = await getAnnouncements()
  } catch (error) {
    announcementError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="about">
    <PageHeader title="关于 dongclaw" description="版本信息与更新" />

    <div class="about__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="bootEndpoints.versionCheck" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!version" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <NoticeBar
          v-if="version.state !== 'UP_TO_DATE'"
          :tone="version.state === 'FORCED_UPDATE' ? 'danger' : 'info'"
          :text="`${stateText[version.state] ?? version.state}${version.latestVersion ? `（v${version.latestVersion}）` : ''}`"
          :action-label="version.downloadUrl ? '去下载' : null"
          @action="openDownload"
        />

        <section class="dc-card about__card">
          <BrandLogo class="about__logo" variant="full" />
          <p class="dc-section-label">当前版本</p>
          <p class="about__version">v{{ version.currentVersion }}</p>
          <p class="dc-hint">{{ stateText[version.state] ?? version.state }}</p>
        </section>

        <section v-if="version.componentVersions.length > 0" class="dc-card about__card">
          <p class="dc-section-label">组件版本</p>
          <div v-for="component in version.componentVersions" :key="component.name" class="dc-row about__component">
            <span class="dc-grow">{{ component.name }}</span>
            <span class="dc-hint dc-mono">{{ component.version }}</span>
          </div>
        </section>

        <section v-if="version.changelog.length > 0" class="dc-card about__card">
          <p class="dc-section-label">更新内容</p>
          <p v-for="line in version.changelog" :key="line" class="dc-hint">· {{ line }}</p>
        </section>

        <section v-if="announcements.length > 0" class="dc-card about__card">
          <p class="dc-section-label">公告</p>
          <div v-for="item in announcements" :key="item.announcementId" class="about__announcement">
            <p>{{ item.title }}</p>
            <p class="dc-hint">{{ item.body }}</p>
            <p class="dc-hint">{{ formatDateTime(item.publishedAt) }}</p>
          </div>
        </section>

        <section v-else-if="announcementError" class="dc-card about__card">
          <p class="dc-section-label">公告</p>
          <p class="dc-hint dc-hint--danger">公告加载失败：{{ announcementError }}</p>
          <button class="dc-button dc-button--text" type="button" @click="load">重试</button>
        </section>

        <section class="dc-card about__card">
          <p class="dc-section-label">协议</p>
          <div class="dc-row">
            <button
              class="dc-button dc-button--text"
              type="button"
              @click="router.push({ name: 'legal-document', params: { documentKey: 'USER_AGREEMENT' } })"
            >
              用户协议
            </button>
            <button
              class="dc-button dc-button--text"
              type="button"
              @click="router.push({ name: 'legal-document', params: { documentKey: 'PRIVACY_POLICY' } })"
            >
              隐私政策
            </button>
          </div>
        </section>

        <section class="dc-card about__card">
          <p class="dc-section-label">诊断</p>
          <p class="dc-hint">遇到问题时可以跑一次自检，把结果发给客服。</p>
          <button class="dc-button dc-button--outlined" type="button" @click="router.push({ name: 'settings-diagnostics' })">
            运行自检
          </button>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.about {
  display: grid;
  min-height: 0;
  background: var(--dc-canvas);
  grid-template-rows: auto minmax(0, 1fr);
}

.about__body {
  display: grid;
  max-width: 620px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-6) var(--dc-space-8);
}

.about__card {
  display: grid;
  gap: var(--dc-space-2);
  justify-items: start;
}

.about__version {
  font-size: var(--dc-text-xl);
  font-weight: 600;
}

.about__component,
.about__card .dc-row {
  width: 100%;
}

.about__announcement {
  display: grid;
  gap: 2px;
}

.about__logo {
  width: 220px;
  margin-bottom: var(--dc-space-3);
}
</style>
