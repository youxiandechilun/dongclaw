<script setup lang="ts">
/**
 * 未匹配路由。不做任何请求，只提供回到工作台的出口。
 */
import { useRouter } from 'vue-router'
import { Compass } from '@element-plus/icons-vue'

const router = useRouter()
</script>

<template>
  <div class="not-found">
    <span class="not-found__mark"><Compass aria-hidden="true" /></span>
    <h1 class="not-found__title">这个页面不存在</h1>
    <p class="dc-hint">地址可能拼错了，或者这个功能已经挪到别处。</p>
    <button class="dc-button dc-button--primary" type="button" @click="router.replace({ name: 'workspace' })">
      回到工作台
    </button>
  </div>
</template>

<style scoped>
.not-found {
  display: grid;
  height: 100%;
  align-content: center;
  justify-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-8);
  background: var(--dc-canvas);
  text-align: center;
}

.not-found__mark {
  display: grid;
  width: 64px;
  height: 64px;
  border-radius: var(--dc-radius-lg);
  background: var(--dc-accent-weak);
  color: var(--dc-accent-strong);
  place-items: center;
}

.not-found__mark svg {
  width: 30px;
  height: 30px;
}

.not-found__title {
  font-size: var(--dc-text-lg);
  font-weight: 600;
}
</style>
