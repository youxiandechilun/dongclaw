<script setup lang="ts">
import { Check } from '@element-plus/icons-vue'

defineProps<{ readonly active: 1 | 2 | 3 | 4 }>()

const steps = ['角色访谈', '命名', '头像', '确认'] as const
</script>

<template>
  <ol class="wizard-stepper" aria-label="创建进度">
    <li
      v-for="(step, index) in steps"
      :key="step"
      class="wizard-stepper__item"
      :aria-current="index + 1 === active ? 'step' : undefined"
      :class="{
        'wizard-stepper__item--active': index + 1 === active,
        'wizard-stepper__item--done': index + 1 < active,
      }"
    >
      <span class="wizard-stepper__number">
        <Check v-if="index + 1 < active" aria-hidden="true" />
        <template v-else>{{ index + 1 }}</template>
      </span>
      <span>{{ step }}</span>
    </li>
  </ol>
</template>

<style scoped>
.wizard-stepper {
  display: grid;
  padding: var(--dc-space-3) var(--dc-space-6);
  border-bottom: 1px solid var(--dc-border);
  background: var(--dc-surface);
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.wizard-stepper__item {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
}

.wizard-stepper__item:not(:last-child)::after {
  position: absolute;
  top: 50%;
  right: -18%;
  width: 36%;
  height: 1px;
  background: var(--dc-border);
  content: '';
}

.wizard-stepper__number {
  display: grid;
  width: 22px;
  height: 22px;
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-pill);
  background: var(--dc-surface);
  place-items: center;
}

.wizard-stepper__number svg { width: 12px; height: 12px; }
.wizard-stepper__item--active { color: var(--dc-accent-strong); font-weight: 600; }

.wizard-stepper__item--active .wizard-stepper__number,
.wizard-stepper__item--done .wizard-stepper__number {
  border-color: var(--dc-accent);
  background: var(--dc-accent);
  color: var(--dc-white);
}
</style>
