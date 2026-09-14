<script setup lang="ts">
/**
 * 开发会话悬浮标记。
 *
 * 只要通过开发入口登录就保持可见，明确当前身份来自数据库示例用户。
 */
import { useRouter } from 'vue-router'
import { useSessionStore } from '../../../stores/session-store'

const session = useSessionStore()
const router = useRouter()

function exitDevelopmentSession(): void {
  session.clearSession()
  void router.push({ name: 'login' })
}
</script>

<template>
  <div
    v-if="session.isDevelopmentSession"
    class="dev-banner"
    role="status"
    title="当前通过仅开发环境开放的接口登录数据库示例用户。"
  >
    <span class="dev-banner__tag">开发用户</span>
    <span>真实账号 · 真实接口</span>
    <button class="dc-button dc-button--text dev-banner__exit" type="button" @click="exitDevelopmentSession">
      退出登录
    </button>
  </div>
</template>

<style scoped>
.dev-banner {
  position: fixed;
  z-index: 40;
  right: var(--dc-space-4);
  bottom: 38px;
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
  min-height: 30px;
  padding: 3px 6px 3px 10px;
  border: 1px solid var(--dc-border-strong);
  border-radius: var(--dc-radius-pill);
  background: rgb(255 255 255 / 94%);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
  box-shadow: var(--dc-shadow);
  backdrop-filter: blur(8px);
}

.dev-banner__tag {
  padding: 0 var(--dc-space-2);
  border-radius: var(--dc-radius-pill);
  background: var(--dc-surface-strong);
  color: var(--dc-text);
  font-size: var(--dc-text-xs);
  font-weight: 600;
}

.dev-banner__exit {
  min-height: 24px;
  padding: 0 var(--dc-space-2);
  color: var(--dc-text-sub);
}
</style>
