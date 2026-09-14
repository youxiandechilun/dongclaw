<script setup lang="ts">
/** 居中模态外壳。所有确认、扫码、协议、诊断类弹窗复用它。 */
import { Close } from '@element-plus/icons-vue'
withDefaults(
  defineProps<{
    readonly title: string
    readonly subtitle?: string | null
    readonly width?: number
    readonly tone?: 'default' | 'warning' | 'danger'
    readonly closable?: boolean
  }>(),
  { subtitle: null, width: 520, tone: 'default', closable: true },
)

const emit = defineEmits<{ close: [] }>()
</script>

<template>
  <div class="modal-shell" role="dialog" aria-modal="true" :aria-label="title">
    <div class="modal-shell__panel" :class="`modal-shell__panel--${tone}`" :style="{ maxWidth: `${width}px` }">
      <header class="modal-shell__head">
        <div class="dc-grow">
          <h2 class="dc-panel-title">{{ title }}</h2>
          <p v-if="subtitle" class="dc-hint">{{ subtitle }}</p>
        </div>
        <button
          v-if="closable"
          class="dc-button dc-button--icon"
          type="button"
          aria-label="关闭"
          @click="emit('close')"
        >
          <Close class="modal-shell__close-icon" aria-hidden="true" />
        </button>
      </header>
      <div class="modal-shell__body dc-scroll">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="modal-shell__foot">
        <slot name="footer" />
      </footer>
    </div>
  </div>
</template>

<style scoped>
.modal-shell {
  position: absolute;
  z-index: 40;
  display: grid;
  padding: var(--dc-space-8);
  background: var(--dc-overlay);
  inset: 0;
  place-items: center;
}

.modal-shell__panel {
  display: grid;
  overflow: hidden;
  width: 100%;
  max-height: 100%;
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-lg);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow-lg);
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.modal-shell__panel--warning {
  border-top: 3px solid var(--dc-clay);
}

.modal-shell__panel--danger {
  border-top: 3px solid var(--dc-danger);
}

.modal-shell__head {
  display: flex;
  align-items: flex-start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-6) var(--dc-space-6) var(--dc-space-4);
}

.modal-shell__body {
  padding: 0 var(--dc-space-6) var(--dc-space-6);
}

.modal-shell__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-4) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
}

.modal-shell__close-icon {
  width: 18px;
  height: 18px;
}
</style>
