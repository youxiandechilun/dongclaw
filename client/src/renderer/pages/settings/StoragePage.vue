<script setup lang="ts">
/**
 * 存储管理。容量构成来自 U 盘真实数据，清理临时文件是真实操作。
 * 容量统计与清理均由 Windows 客户端直接操作当前 U 盘。
 */
import { computed, onMounted, ref } from 'vue'
import type { DeviceStorageBreakdown } from '../../../api/contract/device'
import type { TemporaryStorageUsage } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { getStorageBreakdown } from '../../../api/modules/device'
import { clearTemporaryFiles, getTemporaryStorageUsage } from '../../../api/modules/settings'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const breakdown = ref<DeviceStorageBreakdown | null>(null)
const temporary = ref<TemporaryStorageUsage | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const clearing = ref(false)
const actionError = ref<string | null>(null)
const clearedHint = ref<string | null>(null)

/** 各分类占比按真实字节算，不足 1% 时不显示条形以免误导。 */
const segments = computed(() => {
  const data = breakdown.value
  if (!data) return []
  const total = Number(data.totalBytes)
  if (!Number.isFinite(total) || total <= 0) return []
  const rows: readonly { key: string; label: string; bytes: string }[] = [
    { key: 'session', label: '会话记录', bytes: data.sessionBytes },
    { key: 'material', label: '会话资料', bytes: data.materialBytes },
    { key: 'result', label: '成果文件', bytes: data.resultBytes },
    { key: 'skill', label: 'Skill 安装包', bytes: data.skillPackageBytes },
    { key: 'temporary', label: '临时文件', bytes: data.temporaryBytes },
  ]
  return rows.map((row) => ({
    ...row,
    percent: Math.round((Number(row.bytes) / total) * 1000) / 10,
  }))
})

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    const [storage, temp] = await Promise.all([getStorageBreakdown(), getTemporaryStorageUsage()])
    breakdown.value = storage
    temporary.value = temp
  } catch (error) {
    breakdown.value = null
    temporary.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function clear(): Promise<void> {
  clearing.value = true
  actionError.value = null
  clearedHint.value = null
  try {
    const result = await clearTemporaryFiles(newIdempotencyKey())
    clearedHint.value = `已释放 ${formatBytes(result.freedBytes)}。`
    await load()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    clearing.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="storage">
    <PageHeader title="存储管理" description="这些数据都在你手上的 U 盘里" />

    <div class="storage__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!breakdown" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <section class="dc-card storage__summary">
          <p class="dc-section-label">总容量</p>
          <p class="storage__total">{{ formatBytes(breakdown.totalBytes) }}</p>
          <p class="dc-hint">剩余 {{ formatBytes(breakdown.freeBytes) }}</p>

          <div v-if="segments.length > 0" class="storage__bar" role="img" aria-label="容量构成">
            <span
              v-for="segment in segments"
              :key="segment.key"
              class="storage__segment"
              :class="`storage__segment--${segment.key}`"
              :style="{ width: `${segment.percent}%` }"
            />
          </div>

          <ul class="storage__legend">
            <li v-for="segment in segments" :key="segment.key" class="dc-row">
              <span class="storage__dot" :class="`storage__segment--${segment.key}`" aria-hidden="true" />
              <span class="dc-grow">{{ segment.label }}</span>
              <span class="dc-hint dc-mono">{{ formatBytes(segment.bytes) }}</span>
            </li>
          </ul>
        </section>

        <section v-if="temporary" class="dc-card storage__temp">
          <p class="dc-section-label">临时文件</p>
          <p>{{ formatBytes(temporary.temporaryBytes) }}</p>
          <p class="dc-hint dc-mono">成果目录 {{ temporary.resultDirectoryPath }}</p>
          <p class="dc-hint">清理临时文件不会删除你的成果与会话记录。</p>
          <button class="dc-button dc-button--outlined" type="button" :disabled="clearing" @click="clear">
            <span v-if="clearing" class="dc-spinner" aria-hidden="true" />
            清理临时文件
          </button>
          <p v-if="clearedHint" class="dc-hint">{{ clearedHint }}</p>
          <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.storage {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.storage__body {
  display: grid;
  max-width: 620px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.storage__summary,
.storage__temp {
  display: grid;
  gap: var(--dc-space-2);
  justify-items: start;
}

.storage__total {
  font-size: var(--dc-text-xl);
  font-weight: 600;
}

.storage__bar {
  display: flex;
  overflow: hidden;
  width: 100%;
  height: 10px;
  border-radius: var(--dc-radius-pill);
  background: var(--dc-surface-sub);
}

.storage__segment {
  height: 100%;
}

.storage__dot {
  width: 8px;
  height: 8px;
  flex: none;
  border-radius: 50%;
}

.storage__segment--session {
  background: var(--dc-accent);
}

.storage__segment--material {
  background: var(--dc-accent-strong);
}

.storage__segment--result {
  background: var(--dc-clay);
}

.storage__segment--skill {
  background: var(--dc-text-sub);
}

.storage__segment--temporary {
  background: var(--dc-border);
}

.storage__legend {
  display: grid;
  width: 100%;
  gap: var(--dc-space-1);
}
</style>
