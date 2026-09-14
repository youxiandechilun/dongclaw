<script setup lang="ts">
/**
 * 助手头像。图片地址由服务端下发，客户端不打包头像资源。
 * 地址缺失或加载失败时显示中性占位框，不使用内置卡通图。
 */
import { computed, ref } from 'vue'
import { User } from '@element-plus/icons-vue'
import { resolveApiResourceUrl } from '../../../api/core/http'

const props = withDefaults(
  defineProps<{
    readonly url?: string | null
    readonly name?: string | null
    readonly size?: number
  }>(),
  { url: null, name: null, size: 28 },
)

const failed = ref(false)
const showImage = computed(() => Boolean(props.url) && !failed.value)
const imageUrl = computed(() => resolveApiResourceUrl(props.url) ?? '')
const initial = computed(() => (props.name ? props.name.slice(-1) : ''))
</script>

<template>
  <span
    class="assistant-avatar"
    :style="{ width: `${size}px`, height: `${size}px`, fontSize: `${Math.round(size * 0.4)}px` }"
  >
    <img v-if="showImage" :src="imageUrl" :alt="name ?? '助手头像'" @error="failed = true" />
    <span v-else-if="initial" aria-hidden="true">{{ initial }}</span>
    <User v-else class="assistant-avatar__fallback" aria-hidden="true" />
  </span>
</template>

<style scoped>
.assistant-avatar {
  display: inline-grid;
  overflow: hidden;
  flex: none;
  border-radius: 50%;
  background: var(--dc-surface-sub);
  color: var(--dc-text-sub);
  place-items: center;
}

.assistant-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.assistant-avatar__fallback {
  width: 52%;
  height: 52%;
}
</style>
