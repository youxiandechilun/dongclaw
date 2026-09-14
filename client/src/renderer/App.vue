<script setup lang="ts">
/**
 * 应用根组件。提供桌面标题栏，具体业务布局由 AppShell 与各关卡页自己决定。
 */
import DesktopTitleBar from './components/shell/DesktopTitleBar.vue'
</script>

<template>
  <div class="desktop-frame">
    <DesktopTitleBar />
    <div class="desktop-frame__content">
      <RouterView />
    </div>
  </div>
</template>

<style scoped>
.desktop-frame {
  display: grid;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background: #fff;
  grid-template-rows: 40px minmax(0, 1fr);
}

.desktop-frame__content {
  min-width: 0;
  min-height: 0;
  overflow: hidden;
}

.desktop-frame__content > :deep(*) {
  height: 100%;
}
</style>
