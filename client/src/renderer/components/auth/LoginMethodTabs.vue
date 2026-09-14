<script setup lang="ts">
import { ChatDotRound, Iphone } from '@element-plus/icons-vue'

type LoginMethod = 'phone' | 'wechat'

defineProps<{ readonly active: LoginMethod }>()
const emit = defineEmits<{ select: [method: LoginMethod] }>()
</script>

<template>
  <div class="login-methods" role="tablist" aria-label="登录方式">
    <button
      class="login-methods__item"
      :class="{ 'login-methods__item--active': active === 'phone' }"
      type="button"
      role="tab"
      :aria-selected="active === 'phone'"
      @click="emit('select', 'phone')"
    >
      <Iphone class="login-methods__icon" aria-hidden="true" />
      手机号登录
    </button>
    <button
      class="login-methods__item"
      :class="{ 'login-methods__item--active': active === 'wechat' }"
      type="button"
      role="tab"
      :aria-selected="active === 'wechat'"
      @click="emit('select', 'wechat')"
    >
      <ChatDotRound class="login-methods__icon" aria-hidden="true" />
      微信扫码
    </button>
  </div>
</template>

<style scoped>
.login-methods {
  display: grid;
  border-bottom: 1px solid var(--dc-border);
  grid-template-columns: 1fr 1fr;
}

.login-methods__item {
  position: relative;
  display: flex;
  height: 50px;
  align-items: center;
  justify-content: center;
  gap: var(--dc-space-2);
  background: transparent;
  color: var(--dc-text-sub);
  cursor: pointer;
  font-weight: 600;
  transition: background var(--dc-transition), color var(--dc-transition);
}

.login-methods__item:hover { background: var(--dc-accent-tint); }

.login-methods__item--active { color: var(--dc-accent-strong); }

.login-methods__item--active::after {
  position: absolute;
  right: var(--dc-space-6);
  bottom: -1px;
  left: var(--dc-space-6);
  height: 2px;
  border-radius: var(--dc-radius-pill);
  background: var(--dc-accent);
  content: '';
}

.login-methods__icon { width: 18px; height: 18px; }
</style>
