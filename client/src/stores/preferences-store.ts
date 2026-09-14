import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { UserPreferences } from '../api/contract/settings'
import { apiErrorMessage } from '../api/core/errors'
import { getPreferences } from '../api/modules/settings'
import { useConnectionStore } from './connection-store'

/**
 * 用户偏好。接口未就绪时保持为 null，界面显示等待接口而不是默认值伪装成已保存设置。
 * 助手树手风琴等纯交互开关在偏好缺失时使用组件默认行为，不写入业务存储。
 */
export const usePreferencesStore = defineStore('preferences', () => {
  const preferences = ref<UserPreferences | null>(null)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  const loaded = computed(() => preferences.value !== null)
  /** 偏好未加载时助手树默认非手风琴，属于交互默认值而非业务数据。 */
  const assistantTreeAccordion = computed(() => preferences.value?.assistantTreeAccordion ?? false)

  async function load(): Promise<void> {
    const connection = useConnectionStore()
    loading.value = true
    errorMessage.value = null
    try {
      const next = await getPreferences()
      preferences.value = next
      connection.recordRequestOutcome(null)
      try {
        await applyEffects(next)
      } catch (error) {
        errorMessage.value = `设置已读取，但系统效果应用失败：${apiErrorMessage(error)}`
      }
    } catch (error) {
      preferences.value = null
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    } finally {
      loading.value = false
    }
  }

  /** 设置页保存成功后同步服务端返回的真实值，避免再发一次读请求。 */
  async function applyEffects(next: UserPreferences): Promise<void> {
    document.documentElement.dataset.interfaceScale = next.interfaceScale
    const desktop = window.dongclawDesktop
    if (!desktop) return
    await desktop.setInterfaceScale(next.interfaceScale)
    const applied = await desktop.setLaunchOnSystemStartup(next.launchOnSystemStartup)
    if (applied !== next.launchOnSystemStartup) {
      throw new Error('Windows 开机启动设置未能应用，请检查系统启动项权限。')
    }
    if (next.autoDetectDeviceOnStartup) await desktop.runLocalSelfCheck()
  }

  async function apply(next: UserPreferences): Promise<string | null> {
    preferences.value = next
    try {
      await applyEffects(next)
      errorMessage.value = null
      return null
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      return errorMessage.value
    }
  }

  return { preferences, loading, errorMessage, loaded, assistantTreeAccordion, load, apply }
})
