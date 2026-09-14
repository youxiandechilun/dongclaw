<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'

const props = defineProps<{
  readonly title: string
  readonly deleting: boolean
  readonly errorMessage: string | null
}>()

defineEmits<{ cancel: []; confirm: [] }>()

const cancelButton = ref<HTMLButtonElement | null>(null)
const focusCancel = (): void => { void nextTick(() => cancelButton.value?.focus()) }
onMounted(focusCancel)
watch(() => props.title, focusCancel)
</script>

<template>
  <section
    class="delete-confirm"
    role="alertdialog"
    aria-modal="false"
    aria-labelledby="session-delete-title"
  >
    <p id="session-delete-title" class="delete-confirm__title">删除“{{ title }}”？</p>
    <p class="delete-confirm__copy">会话消息将被删除，已有成果文件保留。</p>
    <p v-if="errorMessage" class="delete-confirm__error">{{ errorMessage }}</p>
    <div class="delete-confirm__actions">
      <button
        ref="cancelButton"
        class="dc-button dc-button--text"
        type="button"
        :disabled="deleting"
        @click="$emit('cancel')"
      >
        取消
      </button>
      <button
        class="dc-button delete-confirm__button"
        type="button"
        :disabled="deleting"
        @click="$emit('confirm')"
      >
        {{ deleting ? '删除中…' : '删除' }}
      </button>
    </div>
  </section>
</template>

<style scoped>
.delete-confirm { position: absolute; z-index: 4; right: var(--dc-space-3); bottom: var(--dc-space-3); left: var(--dc-space-3); display: grid; gap: var(--dc-space-2); padding: var(--dc-space-4); border: 1px solid var(--dc-border-strong); border-radius: var(--dc-radius); background: var(--dc-surface); box-shadow: var(--dc-shadow-lg); }
.delete-confirm__title { font-size: var(--dc-text-sm); font-weight: 700; }
.delete-confirm__copy { color: var(--dc-text-sub); font-size: var(--dc-text-xs); line-height: 1.5; }
.delete-confirm__error { color: var(--dc-danger); font-size: var(--dc-text-xs); line-height: 1.5; }
.delete-confirm__actions { display: flex; justify-content: flex-end; gap: var(--dc-space-2); }
.delete-confirm__button { border-color: var(--dc-danger); background: var(--dc-danger); color: white; }
.delete-confirm__button:hover:not(:disabled) { filter: brightness(.96); }
</style>
