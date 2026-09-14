<script setup lang="ts">
/** 设置区固定二级导航，对齐 08 组设计稿的双栏结构。 */
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { Box, DataAnalysis, InfoFilled, Lock, Setting, Umbrella } from '@element-plus/icons-vue'

const route = useRoute()

const items = [
  { name: 'settings', label: '通用', icon: Setting },
  { name: 'settings-account-security', label: '账户与安全', icon: Lock },
  { name: 'settings-storage', label: 'U盘与存储', icon: Box },
  { name: 'settings-privacy', label: '隐私与数据', icon: Umbrella },
  { name: 'about', label: '关于与更新', icon: InfoFilled },
  { name: 'settings-diagnostics', label: '详细诊断', icon: DataAnalysis },
] as const

function isActive(name: string): boolean {
  if (name === 'settings') return route.name === 'settings' || route.name === 'settings-preferences'
  return route.name === name
}
</script>

<template>
  <div class="settings-layout">
    <aside class="settings-layout__nav" aria-label="设置分类">
      <div class="settings-layout__heading">
        <p>设置</p>
        <span>客户端偏好与数据管理</span>
      </div>
      <nav>
        <RouterLink
          v-for="item in items"
          :key="item.name"
          :to="{ name: item.name }"
          class="settings-layout__item"
          :class="{ 'settings-layout__item--active': isActive(item.name) }"
        >
          <component :is="item.icon" aria-hidden="true" />
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>
    </aside>

    <section class="settings-layout__content">
      <RouterView />
    </section>
  </div>
</template>

<style scoped>
.settings-layout {
  display: grid;
  min-height: 0;
  flex: 1;
  background: var(--dc-canvas);
  grid-template-columns: 188px minmax(0, 1fr);
}

.settings-layout__nav {
  display: grid;
  min-height: 0;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-3);
  border-right: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
}

.settings-layout__heading {
  display: grid;
  gap: 2px;
  padding: 0 var(--dc-space-2);
}

.settings-layout__heading p { font-size: var(--dc-text-lg); font-weight: 700; }
.settings-layout__heading span { color: var(--dc-text-sub); font-size: var(--dc-text-xs); }
.settings-layout__nav nav { display: grid; gap: 3px; }

.settings-layout__item {
  display: flex;
  min-height: 38px;
  align-items: center;
  gap: var(--dc-space-2);
  padding: 0 var(--dc-space-3);
  border-radius: var(--dc-radius-sm);
  color: var(--dc-text-sub);
  text-decoration: none;
}

.settings-layout__item:hover {
  background: var(--dc-hover);
  color: var(--dc-text);
  text-decoration: none;
}

.settings-layout__item--active {
  background: var(--dc-accent-weak);
  color: var(--dc-accent-strong);
  font-weight: 600;
}

.settings-layout__item svg { width: 17px; height: 17px; }

.settings-layout__content {
  display: flex;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
}

.settings-layout__content :deep(> *) { flex: 1; }
</style>
