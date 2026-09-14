<script setup lang="ts">
/** 标注当前区块的目标接口，保证每个操作都能追溯到唯一接口。 */
defineProps<{
  readonly method: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'
  readonly endpoint: string
}>()
</script>

<template>
  <p class="endpoint-notice">
    <span class="dc-chip">{{ method }}</span>
    <code class="dc-truncate">{{ endpoint }}</code>
  </p>
</template>

<style scoped>
.endpoint-notice {
  display: none;
  min-width: 0;
  align-items: center;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
}

.endpoint-notice code {
  overflow: hidden;
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
