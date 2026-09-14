<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { MagicStick } from '@element-plus/icons-vue'
import { resolveApiResourceUrl } from '../../../api/core/http'

const props = withDefaults(defineProps<{
  readonly iconUrl: string | null
  readonly name: string
  readonly size?: number
}>(), { size: 42 })

const failed = ref(false)
const resolvedUrl = computed(() => resolveApiResourceUrl(props.iconUrl))
const hasImage = computed(() => !failed.value && resolvedUrl.value !== null)

watch(() => props.iconUrl, () => { failed.value = false })
</script>

<template>
  <span
    class="skill-icon"
    :style="{ width: `${size}px`, height: `${size}px` }"
    aria-hidden="true"
  >
    <img
      v-if="hasImage"
      :src="resolvedUrl ?? ''"
      alt=""
      loading="lazy"
      @error="failed = true"
    />
    <MagicStick v-else />
  </span>
</template>

<style scoped>
.skill-icon {
  display: inline-grid;
  flex: none;
  overflow: hidden;
  border-radius: var(--dc-radius-sm);
  background: var(--dc-accent-weak);
  color: var(--dc-accent-strong);
  place-items: center;
}

.skill-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.skill-icon svg {
  width: 50%;
  height: 50%;
}
</style>
