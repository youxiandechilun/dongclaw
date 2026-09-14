<script setup lang="ts">
import type { SessionWorkspace } from '../../../electron/preload'
import type { ChatSessionSummary } from '../../../api/contract/session'
import AssistantAvatar from '../shared/AssistantAvatar.vue'

defineProps<{
  readonly session: ChatSessionSummary | null
  readonly localWorkspace: SessionWorkspace | null
}>()

</script>

<template>
  <header class="session-head">
    <AssistantAvatar
      :url="session?.assistantAvatarUrl"
      :name="session?.assistantName"
      :size="48"
      class="session-head__avatar"
    />
    <span class="session-head__copy dc-grow">
      <span class="session-head__title dc-truncate">{{ session?.title ?? '会话' }}</span>
      <span v-if="session" class="dc-hint">{{ session.assistantName }}</span>
      <span v-if="localWorkspace" class="dc-hint dc-truncate" :title="localWorkspace.path">
        工作区：{{ localWorkspace.path }}
      </span>
    </span>
  </header>
</template>

<style scoped>
.session-head {
  display: flex;
  min-height: 84px;
  min-width: 0;
  align-items: center;
  gap: var(--dc-space-4);
  padding: var(--dc-space-3) max(var(--dc-space-8), calc((100% - 860px) / 2));
  border-bottom: 1px solid var(--dc-border);
  background: var(--dc-surface);
}

.session-head__avatar { box-shadow: 0 1px 3px rgb(31 41 55 / 10%); }
.session-head__copy { display: grid; min-width: 0; gap: 2px; }
.session-head__title { font-size: var(--dc-text-lg); font-weight: 700; }
</style>
