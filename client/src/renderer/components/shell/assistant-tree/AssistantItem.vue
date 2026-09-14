<script setup lang="ts">
import { ArrowDown, ArrowRight, Plus } from '@element-plus/icons-vue'
import AssistantAvatar from '../../shared/AssistantAvatar.vue'

withDefaults(defineProps<{
  readonly name: string
  readonly avatarUrl: string | null
  readonly expanded?: boolean
  readonly expandable?: boolean
  readonly enabled?: boolean
  readonly creating?: boolean
}>(), {
  expanded: false,
  expandable: true,
  enabled: true,
  creating: false,
})

defineEmits<{
  toggle: []
  create: []
}>()
</script>

<template>
  <div class="assistant-item">
    <button
      class="assistant-item__main"
      type="button"
      :aria-expanded="expandable ? expanded : undefined"
      @click="$emit('toggle')"
    >
      <span v-if="expandable" class="assistant-item__chevron" aria-hidden="true">
        <component :is="expanded ? ArrowDown : ArrowRight" />
      </span>
      <AssistantAvatar :url="avatarUrl" :name="name" :size="32" />
      <span class="assistant-item__name dc-truncate">{{ name }}</span>
      <span v-if="!enabled" class="dc-chip">已停用</span>
    </button>
    <button
      class="assistant-item__create"
      type="button"
      :disabled="!enabled || creating"
      :aria-label="`使用${name}新建对话`"
      :title="enabled ? '新建对话' : '该 dong虾 已停用'"
      @click.stop="$emit('create')"
    >
      <span v-if="creating" class="dc-spinner" aria-hidden="true" />
      <Plus v-else aria-hidden="true" />
    </button>
  </div>
</template>

<style scoped>
.assistant-item {
  display: flex;
  min-width: 0;
  align-items: center;
  border: 1px solid transparent;
  border-radius: var(--dc-radius-sm);
  transition: background var(--dc-transition), border-color var(--dc-transition);
}

.assistant-item:hover {
  border-color: var(--dc-border);
  background: var(--dc-hover);
}

.assistant-item__main {
  display: flex;
  min-width: 0;
  min-height: 58px;
  flex: 1;
  align-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-2) 2px var(--dc-space-2) var(--dc-space-2);
  border: 0;
  background: transparent;
  color: var(--dc-text);
  cursor: pointer;
  text-align: left;
}

.assistant-item__chevron {
  display: inline-flex;
  width: 16px;
  flex: none;
  color: var(--dc-text-disabled);
}

.assistant-item__chevron svg { width: 12px; height: 12px; }
.assistant-item__name { min-width: 0; flex: 1; font-size: var(--dc-text-md); font-weight: 600; }

.assistant-item__create {
  display: inline-grid;
  width: 38px;
  height: 38px;
  flex: none;
  padding: 0;
  border: 0;
  border-radius: var(--dc-radius-sm);
  margin-right: var(--dc-space-1);
  background: transparent;
  color: var(--dc-text-disabled);
  cursor: pointer;
  place-items: center;
}

.assistant-item__create:hover:not(:disabled) { background: var(--dc-accent-tint); color: var(--dc-accent); }
.assistant-item__create:disabled { color: var(--dc-text-disabled); cursor: not-allowed; }
.assistant-item__create svg { width: 15px; height: 15px; }
</style>
