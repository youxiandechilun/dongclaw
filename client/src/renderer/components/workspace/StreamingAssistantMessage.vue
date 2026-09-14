<script setup lang="ts">
import { computed } from 'vue'
import AssistantAvatar from '../shared/AssistantAvatar.vue'

const props = defineProps<{
  readonly text: string
  readonly assistantName: string | null
  readonly assistantAvatarUrl: string | null
}>()

const waitingForFirstChunk = computed(() => props.text.length === 0)
</script>

<template>
  <article class="streaming-message">
    <AssistantAvatar
      :url="assistantAvatarUrl"
      :name="assistantName"
      :size="36"
      class="streaming-message__avatar"
    />
    <div class="streaming-message__stack">
      <p class="streaming-message__sender">{{ assistantName ?? 'dong虾助手' }}</p>
      <p class="streaming-message__text" aria-live="polite" aria-atomic="false">
        <span v-if="waitingForFirstChunk" class="streaming-message__waiting">
          正在等待模型返回首段内容<span aria-hidden="true">…</span>
        </span>
        <template v-else>{{ text }}</template><span class="streaming-message__caret" aria-hidden="true" />
      </p>
    </div>
  </article>
</template>

<style scoped>
.streaming-message {
  display: flex;
  max-width: 100%;
  align-items: flex-start;
  gap: var(--dc-space-2);
}

.streaming-message__avatar { margin-top: 2px; }

.streaming-message__stack {
  display: grid;
  max-width: min(720px, 82%);
  min-width: 0;
  gap: var(--dc-space-1);
}

.streaming-message__sender {
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
  font-weight: 600;
}

.streaming-message__text {
  padding: var(--dc-space-1) 0;
  font-size: var(--dc-text-md);
  line-height: var(--dc-leading-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.streaming-message__waiting { color: var(--dc-text-sub); }

.streaming-message__caret {
  display: inline-block;
  width: 2px;
  height: 1.05em;
  margin-inline-start: 3px;
  border-radius: 1px;
  background: var(--dc-accent-strong);
  vertical-align: -0.12em;
  animation: streaming-caret 720ms steps(1, end) infinite;
}

@keyframes streaming-caret {
  50% { opacity: 0; }
}

@media (prefers-reduced-motion: reduce) {
  .streaming-message__caret { animation: none; }
}
</style>
