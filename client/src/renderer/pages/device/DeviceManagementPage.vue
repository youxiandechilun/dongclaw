<script setup lang="ts">
/** 当前运行 U 盘的本地授权状态，与登录账号及云端设备绑定记录无关。 */
import { computed, onMounted, ref } from 'vue'
import { useDeviceStore } from '../../../stores/device-store'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime } from '../../utils/format'

const device = useDeviceStore()
const checking = ref(false)
const status = computed(() => device.authorization)
const maskedFingerprint = computed(() => {
  const value = status.value?.volumeFingerprint
  return value ? `${value.slice(0, 12)}…${value.slice(-8)}` : '未读取到卷指纹'
})

async function refresh(): Promise<void> {
  checking.value = true
  await Promise.all([device.loadAuthorization(), device.loadStorage()])
  checking.value = false
}

onMounted(() => void refresh())
</script>

<template>
  <div class="device">
    <PageHeader title="U 盘授权" description="状态直接来自当前运行盘的 license.key，不与账号绑定" />

    <div class="device__body dc-scroll">
      <RequestState v-if="device.loading && !status" state="loading" />
      <RequestState
        v-else-if="!status"
        state="error"
        :message="device.errorMessage ?? '无法读取当前 U 盘授权状态。'"
        @retry="refresh"
      />

      <template v-else>
        <section class="device__summary" :class="{ 'device__summary--invalid': !status.authorized }">
          <span class="device__state-dot dc-dot" :class="status.authorized ? 'dc-dot--accent' : 'dc-dot--danger'" aria-hidden="true" />
          <span class="device__summary-copy">
            <strong>{{ status.authorized ? '当前 U 盘授权有效' : '当前 U 盘授权无效' }}</strong>
            <span class="dc-hint">
              {{ status.authorized ? 'license.key 已通过格式、摘要和当前卷指纹校验。' : status.failureReason }}
            </span>
          </span>
        </section>

        <dl class="device__details">
          <div><dt>授权文件</dt><dd class="dc-mono">{{ status.portableRoot }}\license.key</dd></div>
          <div><dt>授权编号</dt><dd class="dc-mono">{{ status.licenseId ?? '未读取到' }}</dd></div>
          <div><dt>卷指纹</dt><dd class="dc-mono">{{ maskedFingerprint }}</dd></div>
          <div><dt>签发时间</dt><dd>{{ status.issuedAt ? formatDateTime(status.issuedAt) : '未读取到' }}</dd></div>
          <div><dt>容量</dt><dd>{{ formatBytes(status.totalBytes) }}，剩余 {{ formatBytes(status.freeBytes) }}</dd></div>
          <div><dt>检查时间</dt><dd>{{ formatDateTime(status.checkedAt) }}</dd></div>
        </dl>

        <div class="device__actions">
          <button class="dc-button dc-button--outlined" type="button" :disabled="checking" @click="refresh">
            <span v-if="checking" class="dc-spinner" aria-hidden="true" />
            重新检查当前 U 盘
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.device {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}
.device__body {
  display: grid;
  max-width: 720px;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}
.device__summary {
  display: flex;
  align-items: flex-start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-4);
  border-radius: var(--dc-radius);
  background: var(--dc-accent-tint);
}
.device__summary--invalid { background: var(--dc-danger-weak); }
.device__state-dot { margin-top: 7px; }
.device__summary-copy { display: grid; min-width: 0; gap: var(--dc-space-1); }
.device__summary-copy strong { font-size: var(--dc-text-lg); }
.device__details { display: grid; margin: 0; }
.device__details > div {
  display: grid;
  min-width: 0;
  grid-template-columns: 112px minmax(0, 1fr);
  gap: var(--dc-space-4);
  padding: var(--dc-space-3) 0;
  border-bottom: 1px solid var(--dc-border);
}
.device__details dt { color: var(--dc-text-sub); }
.device__details dd { min-width: 0; margin: 0; overflow-wrap: anywhere; }
.device__actions { display: flex; }
</style>
