<template>
  <header class="desktop-title-bar" aria-label="应用标题栏">
    <div class="desktop-title-bar__brand">
      <img src="/brand/dongclaw-logo.png" alt="" />
      <span>dongclaw</span>
    </div>
  </header>
</template>

<style scoped>
.desktop-title-bar {
  position: relative;
  z-index: 100;
  display: flex;
  height: 40px;
  flex: none;
  align-items: center;
  padding: 0 138px 0 12px;
  border-bottom: 1px solid #ebece8;
  background: #fff;
  color: #24312b;
  user-select: none;
  -webkit-app-region: drag;
}

.desktop-title-bar__brand {
  display: inline-flex;
  min-width: 0;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 650;
  letter-spacing: 0.01em;
  line-height: 1;
  pointer-events: none;
}

.desktop-title-bar__brand img {
  display: block;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  object-fit: contain;
}
</style>
