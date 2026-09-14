<script setup lang="ts">
/**
 * 品牌功能栏：完整 Logo、品牌名称、图标与文字标签同时可见。
 *
 * 顶部四个主入口：工作台、成果、Skill 大厅、手机连接。
 * 底部三项：U 盘状态、积分、用户。离线时 Skill 大厅与积分置灰并给出原因。
 */
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { Box, Coin, Files, House, Iphone, MagicStick } from '@element-plus/icons-vue'
import { useConnectionStore } from '../../../stores/connection-store'
import { useDeviceStore } from '../../../stores/device-store'
import { usePointsStore } from '../../../stores/points-store'
import { useSessionStore } from '../../../stores/session-store'
import { formatInteger } from '../../utils/format'
import AssistantAvatar from '../shared/AssistantAvatar.vue'
import BrandLogo from '../shared/BrandLogo.vue'

const route = useRoute()
const connection = useConnectionStore()
const device = useDeviceStore()
const points = usePointsStore()
const session = useSessionStore()

const emit = defineEmits<{ openDeviceStatus: [] }>()

const offlineReason = computed(() => connection.cloudFeaturesDisabledReason)

const mainItems = [
  { name: 'workspace', icon: House, label: '工作台' },
  { name: 'result-library', icon: Files, label: '成果' },
  { name: 'skill-market', icon: MagicStick, label: 'Skill 大厅' },
  { name: 'channel-list', icon: Iphone, label: '手机连接' },
] as const

const isActive = (name: string): boolean =>
  name === 'channel-list'
    ? route.path.startsWith('/app/channels')
    : route.matched.some((record) => record.name === name)

/** 余额缺失时显示占位符，不用 0 冒充。 */
const balanceText = computed(() => formatInteger(points.available))

const deviceDotClass = computed(() => {
  if (device.writing) return 'dc-dot--clay'
  if (device.canExitSafely) return 'dc-dot--accent'
  return ''
})
</script>

<template>
  <nav class="rail" aria-label="主功能">
    <RouterLink :to="{ name: 'workspace' }" class="rail__brand" aria-label="dongclaw 工作台">
      <BrandLogo variant="mark" :size="76" />
      <span class="rail__brand-name">dongclaw</span>
    </RouterLink>

    <ul class="rail__group">
      <li v-for="item in mainItems" :key="item.name">
        <RouterLink
          v-if="item.name !== 'skill-market' || !offlineReason"
          :to="{ name: item.name }"
          class="rail__item"
          :class="{ 'rail__item--active': isActive(item.name) }"
          :title="item.label"
          :aria-label="item.label"
        >
          <component :is="item.icon" class="rail__icon" aria-hidden="true" />
          <span class="rail__label">{{ item.label }}</span>
        </RouterLink>
        <span v-else class="rail__item rail__item--disabled" :title="offlineReason" :aria-label="`${item.label}（不可用）`">
          <component :is="item.icon" class="rail__icon" aria-hidden="true" />
          <span class="rail__label">{{ item.label }}</span>
        </span>
      </li>
    </ul>

    <span class="rail__spacer" />

    <ul class="rail__group rail__group--bottom">
      <li>
        <button class="rail__item" type="button" title="U 盘状态" aria-label="U 盘状态" @click="emit('openDeviceStatus')">
          <Box class="rail__icon" aria-hidden="true" />
          <span class="rail__label">U 盘</span>
          <span class="rail__dot dc-dot" :class="deviceDotClass" aria-hidden="true" />
        </button>
      </li>
      <li>
        <RouterLink
          v-if="!offlineReason"
          :to="{ name: 'points-overview' }"
          class="rail__item rail__item--stacked"
          :class="{ 'rail__item--active': isActive('points-overview') }"
          title="积分"
        >
          <Coin class="rail__icon" aria-hidden="true" />
          <span class="rail__label">积分</span>
          <span class="rail__points">{{ balanceText }}</span>
        </RouterLink>
        <span v-else class="rail__item rail__item--stacked rail__item--disabled" :title="offlineReason">
          <Coin class="rail__icon" aria-hidden="true" />
          <span class="rail__label">积分</span>
          <span class="rail__points">{{ balanceText }}</span>
        </span>
      </li>
      <li>
        <RouterLink
          :to="{ name: 'settings' }"
          class="rail__item rail__item--avatar"
          :class="{ 'rail__item--active': route.path.startsWith('/app/settings') }"
          title="账户与设置"
        >
          <AssistantAvatar :url="session.profile?.avatarUrl ?? null" :name="session.profile?.nickname ?? null" :size="28" />
          <span class="rail__label">设置</span>
        </RouterLink>
      </li>
    </ul>
  </nav>
</template>

<style scoped>
.rail {
  display: flex;
  width: var(--dc-rail-width);
  flex: none;
  flex-direction: column;
  align-items: center;
  padding: var(--dc-space-3) var(--dc-space-2);
  border-right: 1px solid var(--dc-border);
  background: var(--dc-surface);
  gap: var(--dc-space-4);
}

.rail__brand {
  display: flex;
  width: 100%;
  align-items: center;
  flex-direction: column;
  gap: 2px;
  padding: 0 var(--dc-space-1) var(--dc-space-3);
  border-bottom: 1px solid var(--dc-border);
  color: var(--dc-text);
  text-decoration: none;
}

.rail__brand:hover { text-decoration: none; }

.rail__brand-name {
  overflow: hidden;
  max-width: 100%;
  font-size: var(--dc-text-md);
  font-weight: 750;
  letter-spacing: -0.02em;
  line-height: 1.2;
  text-overflow: ellipsis;
}

.rail__group {
  display: grid;
  width: 100%;
  justify-items: center;
  gap: var(--dc-space-2);
}

.rail__group li { width: 100%; }

.rail__spacer {
  flex: 1;
}

.rail__item {
  position: relative;
  display: flex;
  width: 100%;
  min-height: 58px;
  border: 0;
  border-radius: var(--dc-radius-sm);
  background: transparent;
  color: var(--dc-text-sub);
  cursor: pointer;
  align-items: center;
  flex-direction: column;
  justify-content: center;
  gap: 4px;
  padding: var(--dc-space-2) var(--dc-space-1);
  text-decoration: none;
  transition: background var(--dc-transition), color var(--dc-transition);
}

.rail__item:hover:not(.rail__item--disabled) {
  background: var(--dc-hover);
  color: var(--dc-text);
  text-decoration: none;
}

.rail__item--active {
  background: var(--dc-surface-strong);
  color: var(--dc-text);
  box-shadow: none;
}

.rail__item--disabled {
  color: var(--dc-text-disabled);
  cursor: not-allowed;
}

.rail__item--stacked {
  gap: 2px;
}

.rail__item--avatar {
  min-height: 62px;
}

.rail__icon {
  width: 22px;
  height: 22px;
  flex: none;
}

.rail__label {
  overflow: hidden;
  max-width: 100%;
  font-size: var(--dc-text-sm);
  font-weight: 600;
  line-height: 1.2;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rail__points {
  font-size: var(--dc-text-xs);
  line-height: 1.2;
}

.rail__dot {
  position: absolute;
  top: 10px;
  right: 24px;
}
</style>
