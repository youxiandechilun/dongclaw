<script setup lang="ts">
/** 细条提示，用于离线、网络异常、写入中、手机任务执行等状态说明。 */
withDefaults(
  defineProps<{
    readonly tone: 'info' | 'accent' | 'warning' | 'danger'
    readonly text: string
    readonly actionLabel?: string | null
    readonly busy?: boolean
  }>(),
  { actionLabel: null, busy: false },
)

const emit = defineEmits<{ action: [] }>()
</script>

<template>
  <div class="notice-bar" :class="`notice-bar--${tone}`" role="status">
    <span v-if="busy" class="dc-spinner" aria-hidden="true" />
    <span v-else class="dc-dot" :class="tone === 'warning' ? 'dc-dot--clay' : tone === 'danger' ? 'dc-dot--danger' : tone === 'accent' ? 'dc-dot--accent' : ''" aria-hidden="true" />
    <span class="dc-grow">{{ text }}</span>
    <button
      v-if="actionLabel"
      class="dc-button dc-button--text"
      type="button"
      @click="emit('action')"
    >
      {{ actionLabel }}
    </button>
  </div>
</template>

<style scoped>
.notice-bar {
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-2) var(--dc-space-4);
  border-radius: var(--dc-radius-sm);
  font-size: var(--dc-text-sm);
}

.notice-bar--info {
  background: var(--dc-surface-sub);
  color: var(--dc-text-sub);
}

.notice-bar--accent {
  background: var(--dc-accent-weak);
  color: var(--dc-accent);
}

.notice-bar--warning {
  background: var(--dc-clay-weak);
  color: var(--dc-clay);
}

.notice-bar--danger {
  background: var(--dc-danger-weak);
  color: var(--dc-danger);
}
</style>
