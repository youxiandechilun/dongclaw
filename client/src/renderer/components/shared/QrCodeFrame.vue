<script setup lang="ts">
/**
 * 二维码框。登录扫码、支付扫码、渠道绑定扫码共用。
 * 二维码图片一律由服务端生成，客户端不生成也不缓存二维码内容。
 */
withDefaults(
  defineProps<{
    readonly imageUrl?: string | null
    readonly caption?: string | null
    readonly validityText?: string | null
    readonly stateText?: string | null
    readonly busy?: boolean
    readonly size?: number
  }>(),
  { imageUrl: null, caption: null, validityText: null, stateText: null, busy: false, size: 180 },
)

const emit = defineEmits<{ refresh: [] }>()
</script>

<template>
  <div class="qr-frame">
    <div class="qr-frame__box" :style="{ width: `${size}px`, height: `${size}px` }">
      <img v-if="imageUrl" :src="imageUrl" alt="二维码" />
      <p v-else class="dc-hint qr-frame__pending" role="status" aria-live="polite">二维码由接口下发</p>
    </div>
    <p v-if="caption" class="qr-frame__caption">{{ caption }}</p>
    <p v-if="validityText" class="dc-hint">{{ validityText }}</p>
    <p v-if="stateText" class="dc-row qr-frame__state" role="status" aria-live="polite">
      <span v-if="busy" class="dc-spinner" aria-hidden="true" />
      <span class="dc-hint">{{ stateText }}</span>
    </p>
    <button class="dc-button dc-button--text" type="button" @click="emit('refresh')">刷新二维码</button>
  </div>
</template>

<style scoped>
.qr-frame {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-2);
  text-align: center;
}

.qr-frame__box {
  display: grid;
  overflow: hidden;
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  place-items: center;
}

.qr-frame__box img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.qr-frame__pending {
  padding: var(--dc-space-4);
}

.qr-frame__caption {
  font-size: var(--dc-text-md);
  font-weight: 600;
}

.qr-frame__state {
  justify-content: center;
}
</style>
