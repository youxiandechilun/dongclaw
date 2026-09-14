<script setup lang="ts">
/**
 * 统一的加载、空、错误与离线态。
 *
 * 错误态明确说明是真实接口请求失败，并提供重试；不做任何前端数据兜底。
 */
import { computed } from 'vue'
import { Box, Clock, Connection, Warning } from '@element-plus/icons-vue'
const props = withDefaults(
  defineProps<{
    readonly state: 'loading' | 'empty' | 'error' | 'offline' | 'waiting-endpoint'
    readonly message?: string | null
    /** 空态标题与说明，由调用页面按业务给出。 */
    readonly emptyTitle?: string
    readonly emptyDescription?: string
    readonly compact?: boolean
  }>(),
  {
    message: null,
    emptyTitle: '暂无数据',
    emptyDescription: '接口已返回空结果，没有使用前端数据补齐。',
    compact: false,
  },
)

const emit = defineEmits<{ retry: [] }>()

const displayMessage = computed(() => {
  const message = props.message
  if (!message) return null
  if (/failed to fetch|无法连接后端|networkerror/i.test(message)) return '无法连接服务，请检查网络后重试。'
  return message
})
</script>

<template>
  <div class="request-state" :class="{ 'request-state--compact': compact }" role="status" aria-live="polite">
    <template v-if="state === 'loading'">
      <span class="dc-spinner request-state__spinner" aria-hidden="true" />
      <p class="request-state__title">正在加载</p>
    </template>

    <template v-else-if="state === 'empty'">
      <span class="request-state__visual"><Box aria-hidden="true" /></span>
      <p class="request-state__title">{{ emptyTitle }}</p>
      <p class="dc-hint">{{ emptyDescription }}</p>
    </template>

    <template v-else-if="state === 'offline'">
      <span class="request-state__visual request-state__visual--clay"><Connection aria-hidden="true" /></span>
      <p class="request-state__title request-state__title--clay">离线，无法获取云端数据</p>
      <p class="dc-hint">{{ displayMessage ?? '恢复网络后可重新加载。本地会话与成果仍可查看。' }}</p>
      <button class="dc-button dc-button--outlined" type="button" @click="emit('retry')">重新请求</button>
    </template>

    <template v-else-if="state === 'waiting-endpoint'">
      <span class="request-state__visual"><Clock aria-hidden="true" /></span>
      <p class="request-state__title">功能暂不可用</p>
      <p class="dc-hint">{{ displayMessage ?? '服务暂未开放这项功能。' }}</p>
    </template>

    <template v-else>
      <span class="request-state__visual request-state__visual--danger"><Warning aria-hidden="true" /></span>
      <p class="request-state__title request-state__title--clay">暂时无法加载内容</p>
      <p class="dc-hint">{{ displayMessage ?? '服务没有返回可识别的信息，请稍后重试。' }}</p>
      <button class="dc-button dc-button--outlined" type="button" @click="emit('retry')">重新请求</button>
    </template>
  </div>
</template>

<style scoped>
.request-state {
  display: grid;
  width: min(100%, 560px);
  min-height: 230px;
  max-width: 560px;
  align-content: center;
  align-self: center;
  justify-self: center;
  justify-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-8);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  box-shadow: none;
  text-align: center;
}

.request-state--compact {
  min-height: 120px;
  padding: var(--dc-space-5);
}

.request-state__title {
  color: var(--dc-text);
  font-size: var(--dc-text-md);
  font-weight: 650;
}

.request-state__title--clay {
  color: var(--dc-danger);
}

.request-state .dc-hint {
  max-width: 420px;
}

.request-state .dc-button {
  margin-top: var(--dc-space-2);
}

.request-state__visual {
  display: grid;
  width: 48px;
  height: 48px;
  border-radius: var(--dc-radius-lg);
  margin-bottom: var(--dc-space-2);
  background: var(--dc-accent-weak);
  color: var(--dc-accent-strong);
  place-items: center;
}

.request-state__visual svg {
  width: 23px;
  height: 23px;
}

.request-state__visual--clay {
  background: var(--dc-clay-weak);
  color: var(--dc-clay-strong);
}

.request-state__visual--danger {
  background: var(--dc-danger-weak);
  color: var(--dc-danger);
}

.request-state__spinner {
  width: 24px;
  height: 24px;
  margin-bottom: var(--dc-space-2);
}
</style>
