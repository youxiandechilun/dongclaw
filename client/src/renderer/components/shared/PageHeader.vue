<script setup lang="ts">
/** 内容区通用页头，标题在左，操作区在右。 */
withDefaults(defineProps<{ readonly title: string; readonly description?: string | null }>(), {
  description: null,
})
</script>

<template>
  <header class="page-header">
    <div class="page-header__copy dc-grow">
      <h1 class="page-header__title">{{ title }}</h1>
      <p v-if="description" class="page-header__description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="dc-row">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  min-height: 86px;
  align-items: center;
  gap: var(--dc-space-4);
  padding: var(--dc-space-4) var(--dc-space-6);
  border-bottom: 1px solid var(--dc-border);
  background: var(--dc-surface);
}

.page-header__copy {
  display: grid;
  gap: 2px;
}

.page-header__title {
  font-size: var(--dc-text-lg);
  font-weight: 700;
  line-height: var(--dc-leading-tight);
}

.page-header__description {
  margin-top: 2px;
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
}
</style>
