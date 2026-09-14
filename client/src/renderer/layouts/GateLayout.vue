<script setup lang="ts">
/** 启动、登录与绑定页共享的品牌双栏骨架。 */
import { computed } from 'vue'
import BrandLogo from '../components/shared/BrandLogo.vue'

const props = withDefaults(
  defineProps<{
    readonly title: string
    readonly subtitle?: string | null
    readonly width?: number
    readonly bodyHeight?: number | string | null
    readonly showCompactLogo?: boolean
    readonly reserveFooterSpace?: boolean
  }>(),
  {
    subtitle: null,
    width: 520,
    bodyHeight: null,
    showCompactLogo: true,
    reserveFooterSpace: false,
  },
)

const panelWidth = computed(() => Math.max(1120, props.width + 560))
const bodyStyle = computed(() => {
  if (props.bodyHeight === null) return undefined
  const height = typeof props.bodyHeight === 'number' ? `${props.bodyHeight}px` : props.bodyHeight
  return { height }
})
</script>

<template>
  <div class="gate">
    <div class="gate__panel" :style="{ maxWidth: `${panelWidth}px` }">
      <aside class="gate__brand" aria-label="dongclaw 品牌介绍">
        <BrandLogo variant="full" />
        <div class="gate__brand-copy">
          <h2>你的随身 AI 办公工作台</h2>
          <p>从授权 U 盘启动，让文档、数据与工作成果始终伴你左右。</p>
        </div>
        <ul class="gate__features" aria-label="产品特点">
          <li><span class="dc-dot dc-dot--accent" /> 本地工作资料随 U 盘携带</li>
          <li><span class="dc-dot dc-dot--clay" /> 多只 dong虾 覆盖常用办公任务</li>
        </ul>
      </aside>

      <section class="gate__content">
        <header class="gate__head">
          <BrandLogo v-if="showCompactLogo" class="gate__compact-logo" variant="mark" :size="48" />
          <div>
            <h1 class="gate__title">{{ title }}</h1>
            <p v-if="subtitle" class="dc-hint">{{ subtitle }}</p>
          </div>
        </header>
        <main class="gate__body" :style="bodyStyle">
          <slot />
        </main>
        <footer v-if="$slots.footer || reserveFooterSpace" class="gate__foot"><slot name="footer" /></footer>
      </section>
    </div>
  </div>
</template>

<style scoped>
.gate {
  display: grid;
  min-height: 100%;
  padding: clamp(var(--dc-space-4), 3vw, var(--dc-space-10));
  background: var(--dc-canvas);
  place-items: center;
}

.gate__panel {
  display: grid;
  overflow: hidden;
  width: 100%;
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-lg);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow-lg);
  grid-template-columns: minmax(430px, 0.92fr) minmax(520px, 1.08fr);
}

.gate__brand {
  display: flex;
  min-height: min(760px, calc(100vh - 64px));
  flex-direction: column;
  justify-content: center;
  gap: var(--dc-space-6);
  padding: clamp(var(--dc-space-8), 4vw, 64px);
  border-right: 1px solid var(--dc-border);
  background: var(--dc-surface-sub);
}

.gate__brand :deep(.brand-logo--full) {
  width: min(100%, 360px);
  align-self: center;
  justify-content: center;
}

.gate__brand-copy {
  display: grid;
  gap: var(--dc-space-2);
}

.gate__brand-copy h2 {
  font-size: var(--dc-text-3xl);
  letter-spacing: -0.03em;
  line-height: var(--dc-leading-tight);
}

.gate__brand-copy > p:last-child {
  color: var(--dc-text-sub);
  line-height: var(--dc-leading-relaxed);
}

.gate__features {
  display: grid;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
}

.gate__features li {
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
}

.gate__content {
  display: grid;
  min-height: min(760px, calc(100vh - 64px));
  align-content: center;
  gap: var(--dc-space-6);
  padding: clamp(var(--dc-space-8), 4vw, 64px);
}

.gate__head {
  display: flex;
  min-height: 70px;
  align-items: flex-start;
  gap: var(--dc-space-4);
}

.gate__title {
  margin-top: 2px;
  font-size: var(--dc-text-3xl);
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: var(--dc-leading-tight);
}

.gate__body,
.gate__foot {
  display: grid;
  gap: var(--dc-space-4);
}

.gate__foot {
  min-height: 87px;
  align-content: start;
}

.gate__body :deep(.dc-input),
.gate__body :deep(.dc-select) {
  height: 46px;
  font-size: var(--dc-text-md);
}

.gate__body :deep(.dc-button:not(.dc-button--text)) {
  min-height: 44px;
  font-size: var(--dc-text-md);
}

@media (max-height: 720px) {
  .gate__brand,
  .gate__content {
    min-height: 560px;
    padding: var(--dc-space-8);
  }
}

@media (max-width: 1100px) {
  .gate__panel {
    grid-template-columns: minmax(340px, 0.9fr) minmax(460px, 1.1fr);
  }
}
</style>
