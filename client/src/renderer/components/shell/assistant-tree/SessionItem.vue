<script setup lang="ts">
import { Delete } from '@element-plus/icons-vue'
import AssistantAvatar from '../../shared/AssistantAvatar.vue'

withDefaults(defineProps<{
  readonly title: string
  readonly subtitle?: string | null
  readonly avatarUrl?: string | null
  readonly avatarName?: string | null
  readonly active?: boolean
  readonly child?: boolean
}>(), {
  subtitle: null,
  avatarUrl: null,
  avatarName: null,
  active: false,
  child: false,
})

defineEmits<{
  open: []
  remove: []
  contextmenu: [event: MouseEvent]
}>()
</script>

<template>
  <div
    class="session-item"
    :class="{ 'session-item--active': active, 'session-item--child': child }"
    @contextmenu.prevent="$emit('contextmenu', $event)"
  >
    <button class="session-item__main" type="button" @click="$emit('open')">
      <AssistantAvatar v-if="avatarUrl || avatarName" :url="avatarUrl" :name="avatarName" :size="24" />
      <span class="session-item__copy">
        <span class="session-item__title dc-truncate">{{ title }}</span>
        <span v-if="subtitle" class="dc-hint dc-truncate">{{ subtitle }}</span>
      </span>
    </button>
    <button
      class="session-item__remove"
      type="button"
      :aria-label="`删除会话${title}`"
      title="删除会话"
      @click.stop="$emit('remove')"
    >
      <Delete aria-hidden="true" />
    </button>
  </div>
</template>

<style scoped>
.session-item {
  position: relative;
  display: flex;
  min-width: 0;
  align-items: center;
  border: 1px solid transparent;
  border-radius: var(--dc-radius-sm);
  transition: background var(--dc-transition), border-color var(--dc-transition);
}

.session-item:hover { background: var(--dc-hover); }
.session-item--active { background: var(--dc-surface-strong); color: var(--dc-text); }
.session-item--child { margin-left: var(--dc-space-6); }

.session-item__main {
  display: flex;
  min-width: 0;
  min-height: 42px;
  flex: 1;
  align-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-2) 36px var(--dc-space-2) var(--dc-space-3);
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
  text-align: left;
}

.session-item__copy { display: grid; min-width: 0; flex: 1; gap: 1px; line-height: 1.35; }
.session-item__title { font-size: var(--dc-text-sm); }

.session-item__remove {
  position: absolute;
  top: 50%;
  right: 4px;
  display: inline-grid;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: var(--dc-radius-sm);
  background: transparent;
  color: var(--dc-text-sub);
  cursor: pointer;
  opacity: 0;
  pointer-events: none;
  place-items: center;
  transform: translateY(-50%);
  transition: opacity var(--dc-transition), background var(--dc-transition), color var(--dc-transition);
}

.session-item:hover .session-item__remove,
.session-item:focus-within .session-item__remove,
.session-item--active .session-item__remove {
  opacity: .62;
  pointer-events: auto;
}

.session-item__remove:focus-visible { opacity: 1; outline: 2px solid var(--dc-accent); outline-offset: 1px; }
.session-item__remove:hover { background: var(--dc-danger-weak); color: var(--dc-danger); }
.session-item__remove:hover { opacity: 1; }
.session-item__remove svg { width: 14px; height: 14px; }
</style>
