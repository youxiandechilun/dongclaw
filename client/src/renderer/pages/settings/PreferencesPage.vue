<script setup lang="ts">
/**
 * 通用设置（产品第 12 章）。偏好保存在服务端，本地存储不充当业务数据库。
 *
 * 保存带乐观锁 version。语言选项与交付格式来自服务端返回的当前值，
 * 客户端只提供可选枚举，不预设业务默认值。
 */
import { computed, onMounted, ref } from 'vue'
import type { UserPreferences } from '../../../api/contract/settings'
import { ClientApiError, apiErrorMessage } from '../../../api/core/errors'
import { settingsEndpoints } from '../../../api/endpoints'
import { getPreferences, updatePreferences } from '../../../api/modules/settings'
import { usePreferencesStore } from '../../../stores/preferences-store'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'

const preferences = usePreferencesStore()

const draft = ref<UserPreferences | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const saving = ref(false)
const saveError = ref<string | null>(null)
const saveHint = ref<string | null>(null)
const conflict = ref(false)

const canSave = computed(() => draft.value !== null && !saving.value && !conflict.value)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  conflict.value = false
  try {
    draft.value = { ...(await getPreferences()) }
  } catch (error) {
    draft.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function save(): Promise<void> {
  const current = draft.value
  if (!current) return
  saving.value = true
  saveError.value = null
  saveHint.value = null
  try {
    const updated = await updatePreferences({ ...current, version: current.version })
    draft.value = { ...updated }
    /* 界面缩放与助手树行为由 store 驱动全局，保存后同步一次真实值。 */
    const effectError = await preferences.apply(updated)
    saveHint.value = effectError ? `设置已保存，但系统效果应用失败：${effectError}` : '已保存并生效。'
  } catch (error) {
    if (error instanceof ClientApiError && error.status === 409) {
      conflict.value = true
      saveError.value = '设置已在别处被修改，请重新加载。'
    } else {
      saveError.value = apiErrorMessage(error)
    }
  } finally {
    saving.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="prefs">
    <PageHeader title="通用设置" description="设置保存在你的账号上" />

    <div class="prefs__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="settingsEndpoints.preferences" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!draft" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <label class="dc-field prefs__field">
          <span class="dc-label">界面语言</span>
          <select v-model="draft.language" class="dc-input">
            <option value="zh-CN">简体中文</option>
          </select>
        </label>

        <label class="dc-field prefs__field">
          <span class="dc-label">界面缩放</span>
          <select v-model="draft.interfaceScale" class="dc-input">
            <option value="SMALL">小</option>
            <option value="MEDIUM">中</option>
            <option value="LARGE">大</option>
          </select>
        </label>

        <label class="dc-field prefs__field">
          <span class="dc-label">默认交付格式</span>
          <select v-model="draft.defaultDeliveryFormat" class="dc-input">
            <option value="ORIGINAL">保持原始格式</option>
            <option value="WORD">Word 文档</option>
            <option value="EXCEL">Excel 表格</option>
            <option value="PPT">PowerPoint 演示文稿</option>
            <option value="PDF">PDF 文档</option>
          </select>
        </label>

        <label class="dc-check">
          <input v-model="draft.autoDetectDeviceOnStartup" type="checkbox" />
          <span>登录后自动刷新完整 U 盘诊断</span>
        </label>
        <p class="dc-hint prefs__explanation">启动前的 license.key 授权校验始终执行，不受此开关影响。</p>

        <label class="dc-check">
          <input v-model="draft.launchOnSystemStartup" type="checkbox" />
          <span>开机自动启动</span>
        </label>

        <label class="dc-check">
          <input v-model="draft.notificationsEnabled" type="checkbox" />
          <span>接收任务与账号通知</span>
        </label>

        <label class="dc-check">
          <input v-model="draft.assistantTreeAccordion" type="checkbox" />
          <span>助手树一次只展开一只</span>
        </label>

        <p v-if="saveError" class="dc-hint dc-hint--danger">{{ saveError }}</p>
        <p v-if="saveHint" class="dc-hint">{{ saveHint }}</p>
      </template>
    </div>

    <footer class="prefs__foot">
      <button v-if="conflict" class="dc-button dc-button--outlined" type="button" @click="load">重新加载</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSave" @click="save">
        <span v-if="saving" class="dc-spinner" aria-hidden="true" />
        保存
      </button>
    </footer>
  </div>
</template>

<style scoped>
.prefs {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.prefs__body {
  display: grid;
  max-width: 520px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.prefs__field {
  max-width: 320px;
}

.prefs__explanation { margin-top: calc(var(--dc-space-3) * -1); }

.prefs__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
