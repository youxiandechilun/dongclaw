import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { ClientApiError, isTransportFailure } from '../api/core/errors'

/**
 * 后端可达性与离线态。
 *
 * 离线判定只来自真实请求结果与浏览器 online 事件，不模拟网络状态。
 * 产品 16.7：离线时工作台与成果可用，Skill 大厅与积分充值置灰并给原因。
 */
export type ConnectionStatus = 'unknown' | 'connected' | 'unreachable'

export const OFFLINE_REASON = '离线状态下无法发起云端任务，Skill 大厅与充值暂不可用。'

export const useConnectionStore = defineStore('connection', () => {
  const status = ref<ConnectionStatus>('unknown')
  const lastRequestAt = ref<string | null>(null)
  const lastErrorMessage = ref<string | null>(null)
  /** 浏览器层面的网络状态，作为离线判定的另一个输入。 */
  const networkOnline = ref(navigator.onLine)

  const offline = computed(() => !networkOnline.value || status.value === 'unreachable')

  const label = computed(() => {
    if (!networkOnline.value) return '离线 · 仅可查看本地会话'
    if (status.value === 'connected') return '在线'
    if (status.value === 'unreachable') return '服务未连接'
    return '正在检测连接'
  })

  /** Skill 大厅与充值在离线时置灰，理由必须给出。 */
  const cloudFeaturesDisabledReason = computed(() => (offline.value ? OFFLINE_REASON : null))

  function markConnected(): void {
    status.value = 'connected'
    lastErrorMessage.value = null
    lastRequestAt.value = new Date().toISOString()
  }

  function markUnreachable(message: string | null): void {
    status.value = 'unreachable'
    lastErrorMessage.value = message
    lastRequestAt.value = new Date().toISOString()
  }

  /** 由请求结果驱动：仅传输层失败才视为不可达，业务错误说明后端是活的。 */
  function recordRequestOutcome(error: unknown): void {
    if (error === null || error === undefined) {
      markConnected()
      return
    }
    if (isTransportFailure(error)) {
      markUnreachable(error instanceof ClientApiError ? error.message : null)
      return
    }
    markConnected()
  }

  function setNetworkOnline(online: boolean): void {
    networkOnline.value = online
    if (!online) status.value = 'unreachable'
  }

  return {
    status,
    lastRequestAt,
    lastErrorMessage,
    networkOnline,
    offline,
    label,
    cloudFeaturesDisabledReason,
    markConnected,
    markUnreachable,
    recordRequestOutcome,
    setNetworkOnline,
  }
})
