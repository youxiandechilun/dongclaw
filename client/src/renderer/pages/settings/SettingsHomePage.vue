<script setup lang="ts">
/**
 * 设置入口。只做导航，不自己拉业务数据。
 */
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import PageHeader from '../../components/shared/PageHeader.vue'

const router = useRouter()

const groups: readonly {
  readonly title: string
  readonly items: readonly { readonly name: string; readonly label: string; readonly description: string }[]
}[] = [
  {
    title: '账户',
    items: [
      { name: 'settings-account-security', label: '账号与安全', description: '登录方式、授权设备' },
      { name: 'device-management', label: 'U 盘授权', description: '查看与切换授权设备' },
      { name: 'channel-list', label: '聊天渠道', description: '绑定手机上的聊天软件' },
    ],
  },
  {
    title: '使用',
    items: [
      { name: 'settings-preferences', label: '通用设置', description: '语言、启动、通知、界面缩放' },
      { name: 'settings-storage', label: '存储管理', description: 'U 盘容量与临时文件' },
      { name: 'notifications', label: '通知', description: '任务与账号消息' },
    ],
  },
  {
    title: '其他',
    items: [
      { name: 'settings-privacy', label: '隐私与数据', description: '数据边界、导出、注销' },
      { name: 'about', label: '关于 dongclaw', description: '版本、更新、协议' },
      { name: 'safe-exit', label: '退出应用', description: '写入完成后再退出' },
    ],
  },
]
</script>

<template>
  <div class="settings">
    <PageHeader title="设置" />

    <div class="settings__body dc-scroll">
      <section v-for="group in groups" :key="group.title" class="settings__group">
        <h2 class="dc-section-label">{{ group.title }}</h2>
        <ul class="settings__list">
          <li v-for="item in group.items" :key="item.name">
            <button class="settings__row" type="button" @click="router.push({ name: item.name })">
              <span class="settings__meta">
                <span>{{ item.label }}</span>
                <span class="dc-hint">{{ item.description }}</span>
              </span>
              <ArrowRight class="settings__chevron" aria-hidden="true" />
            </button>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
.settings {
  display: grid;
  min-height: 0;
  background: var(--dc-canvas);
  grid-template-rows: auto minmax(0, 1fr);
}

.settings__body {
  display: grid;
  width: 100%;
  max-width: 1040px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-6) var(--dc-space-8);
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
}

.settings__group {
  display: grid;
  gap: var(--dc-space-2);
}

.settings__list {
  display: grid;
  gap: var(--dc-space-2);
}

.settings__row {
  display: flex;
  width: 100%;
  min-height: 66px;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3) var(--dc-space-4);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
  box-shadow: var(--dc-shadow-sm);
  text-align: left;
  cursor: pointer;
  transition: border-color var(--dc-transition), background var(--dc-transition), transform var(--dc-transition);
}

.settings__row:hover {
  border-color: var(--dc-accent);
  background: var(--dc-accent-tint);
  transform: translateY(-1px);
}

.settings__meta {
  display: grid;
  flex: 1;
  gap: 2px;
}

.settings__chevron {
  width: 15px;
  height: 15px;
  flex: none;
  color: var(--dc-text-sub);
}
</style>
