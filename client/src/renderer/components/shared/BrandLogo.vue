<script setup lang="ts">
withDefaults(
  defineProps<{
    readonly variant?: 'full' | 'mark'
    readonly size?: number
  }>(),
  { variant: 'full', size: 52 },
)
</script>

<template>
  <span
    class="brand-logo"
    :class="`brand-logo--${variant}`"
    :style="variant === 'mark' ? { width: `${size}px`, height: `${size}px` } : undefined"
  >
    <img src="/brand/dongclaw-logo.png" alt="dongclaw" />
  </span>
</template>

<style scoped>
.brand-logo { display: inline-flex; flex: none; }
.brand-logo img { display: block; }

.brand-logo--full img {
  width: min(100%, 360px);
  height: auto;
  object-fit: contain;
}

.brand-logo--mark {
  display: grid;
  overflow: hidden;
  border-radius: var(--dc-radius-sm);
  place-items: center;
}

.brand-logo--mark img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
</style>
