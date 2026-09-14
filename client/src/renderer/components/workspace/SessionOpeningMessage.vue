<script setup lang="ts">
import type { SessionOpening } from '../../../api/contract/session'
import AssistantAvatar from '../shared/AssistantAvatar.vue'

defineProps<{
  readonly assistantName: string | null
  readonly assistantAvatarUrl: string | null
  readonly opening: SessionOpening | null
  readonly errorMessage: string | null
}>()

defineEmits<{
  retry: []
  prompt: [content: string]
}>()
</script>

<template>
  <article class="opening-message">
    <AssistantAvatar :url="assistantAvatarUrl" :name="assistantName" :size="36" />
    <div class="opening-message__stack">
      <p class="opening-message__sender">{{ assistantName ?? 'dong虾助手' }}</p>
      <div class="opening-message__body">
        <p v-if="opening" class="opening-message__greeting">{{ opening.greeting }}</p>
        <p v-else-if="errorMessage" class="dc-hint dc-hint--danger">
          开场内容加载失败：{{ errorMessage }}
          <button class="dc-button dc-button--text" type="button" @click="$emit('retry')">重试</button>
        </p>
        <p v-else class="dc-hint">当前会话没有开场内容。</p>
        <div v-if="opening && opening.suggestedPrompts.length > 0" class="dc-row opening-message__prompts">
          <button
            v-for="prompt in opening.suggestedPrompts"
            :key="prompt.promptId"
            class="dc-chip dc-chip--button"
            type="button"
            @click="$emit('prompt', prompt.label)"
          >
            {{ prompt.label }}
          </button>
        </div>
      </div>
    </div>
  </article>
</template>

<style scoped>
.opening-message { display: flex; max-width: 760px; align-items: flex-start; gap: var(--dc-space-3); padding-top: var(--dc-space-2); }
.opening-message__stack { display: grid; min-width: 0; gap: var(--dc-space-1); }
.opening-message__sender { color: var(--dc-text-sub); font-size: var(--dc-text-xs); font-weight: 600; }
.opening-message__body { display: grid; gap: var(--dc-space-4); }
.opening-message__greeting { max-width: 680px; font-size: var(--dc-text-md); line-height: var(--dc-leading-relaxed); }
.opening-message__prompts { flex-wrap: wrap; justify-content: flex-start; }
</style>
