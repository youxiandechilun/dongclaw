<script setup lang="ts">
/**
 * 手机连接总览（产品第 11 章）。平台清单由服务端下发，客户端不写死五个平台。
 *
 * 手机端下发任务要求客户端在线，在线判定由服务端给出。
 * 目标接口 GET /api/client/v1/chat-channels
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { ChatChannelOverview } from '../../../api/contract/channel'
import { apiErrorMessage } from '../../../api/core/errors'
import { getChannelOverview } from '../../../api/modules/channel'
import NoticeBar from '../../components/shared/NoticeBar.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime } from '../../utils/format'

const router = useRouter()

const overview = ref<ChatChannelOverview | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    overview.value = await getChannelOverview()
  } catch (error) {
    overview.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="channels">
    <PageHeader
      title="手机连接"
      description="连接飞书、钉钉、微信、QQ 等手机渠道，随时给 dong虾 派活"
    />

    <div class="channels__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!overview" state="error" :message="errorMessage" @retry="load" />

      <template v-else>
        <NoticeBar :tone="overview.clientOnline ? 'info' : 'warning'" :text="overview.clientOnlineNote" />

        <RequestState
          v-if="overview.channels.length === 0"
          state="empty"
          empty-title="暂无可绑定的渠道"
          empty-description="接口未返回渠道清单。"
        />

        <ul v-else class="channels__list">
          <li v-for="channel in overview.channels" :key="channel.channelId" class="channels__row">
            <img v-if="channel.iconUrl" class="channels__icon" :src="channel.iconUrl" :alt="channel.platformLabel" />
            <span v-else class="channels__icon channels__icon--empty" aria-hidden="true" />

            <span class="channels__meta">
              <span>{{ channel.platformLabel }}</span>
              <span v-if="channel.bound" class="dc-hint">
                已绑定 {{ channel.maskedIdentity ?? '' }}
                <template v-if="channel.boundAt"> · {{ formatDateTime(channel.boundAt) }}</template>
              </span>
              <span v-else-if="!channel.available" class="dc-hint dc-hint--clay">
                {{ channel.unavailableReason ?? '暂不可用' }}
              </span>
              <span v-else class="dc-hint">未绑定</span>
            </span>

            <button
              v-if="channel.bound"
              class="dc-button dc-button--text"
              type="button"
              @click="router.push({ name: 'channel-unbind', params: { channelId: channel.channelId } })"
            >
              解绑
            </button>
            <button
              v-else
              class="dc-button dc-button--outlined"
              type="button"
              :disabled="!channel.available"
              @click="router.push({ name: 'channel-bind', params: { channelId: channel.channelId } })"
            >
              绑定
            </button>
          </li>
        </ul>
      </template>
    </div>
  </div>
</template>

<style scoped>
.channels {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.channels__body {
  display: grid;
  width: 100%;
  max-width: 760px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-8) var(--dc-space-6);
  margin: 0 auto;
}

.channels__list {
  display: grid;
  border-top: 1px solid var(--dc-border);
}

.channels__row {
  display: flex;
  align-items: center;
  gap: var(--dc-space-3);
  min-height: 72px;
  padding: var(--dc-space-3) var(--dc-space-2);
  border-bottom: 1px solid var(--dc-border);
  background: var(--dc-surface);
}

.channels__icon {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: var(--dc-radius-sm);
  object-fit: cover;
}

.channels__icon--empty {
  background: var(--dc-surface-sub);
  border: 1px solid var(--dc-border);
}

.channels__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}
</style>
