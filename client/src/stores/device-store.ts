import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { DeviceBinding, DeviceStorageBreakdown } from '../api/contract/device'
import type { PortableAuthorizationStatus } from '../electron/preload'
import type { SafeExitPrecheck } from '../api/contract/settings'
import { apiErrorMessage } from '../api/core/errors'
import { getCurrentBinding, getStorageBreakdown } from '../api/modules/device'
import { precheckSafeExit } from '../api/modules/settings'
import { useConnectionStore } from './connection-store'

/**
 * U 盘状态与写入态。
 *
 * 写入状态驱动底部状态条与安全退出按钮：写入中禁止直接退出（产品 3.3、16.7）。
 * 写入标志由 Electron 主进程通过 preload 上报，不在渲染进程编造。
 */
export type WriteState = 'unknown' | 'idle' | 'writing'

export const useDeviceStore = defineStore('device', () => {
  const binding = ref<DeviceBinding | null>(null)
  const authorization = ref<PortableAuthorizationStatus | null>(null)
  const storage = ref<DeviceStorageBreakdown | null>(null)
  const safeExit = ref<SafeExitPrecheck | null>(null)
  const writeState = ref<WriteState>('unknown')
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  const writing = computed(() => writeState.value === 'writing')

  /** 写入中不能直接退出；其余情况以后端预检结论为准。 */
  const canExitSafely = computed(() => !writing.value && safeExit.value?.canExitSafely === true)

  const statusLabel = computed(() => {
    if (writing.value) return '正在写入，请勿拔出'
    if (authorization.value?.authorized) return '当前 U 盘授权有效'
    if (authorization.value) return '当前 U 盘授权无效'
    if (canExitSafely.value) return '当前可以安全退出'
    return 'U 盘状态等待检测'
  })

  function setWriteState(next: WriteState): void {
    writeState.value = next
  }

  /** 从主进程读取真实写入状态。桌面桥不可用时保持 unknown。 */
  async function refreshWriteState(): Promise<void> {
    const desktop = window.dongclawDesktop
    if (!desktop) return
    try {
      writeState.value = await desktop.readWriteState()
    } catch {
      writeState.value = 'unknown'
    }
  }

  async function loadBinding(): Promise<void> {
    const connection = useConnectionStore()
    loading.value = true
    errorMessage.value = null
    try {
      binding.value = await getCurrentBinding()
      connection.recordRequestOutcome(null)
    } catch (error) {
      binding.value = null
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    } finally {
      loading.value = false
    }
  }

  async function loadAuthorization(): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      if (!window.dongclawDesktop) throw new Error('当前不是 dongclaw Windows 客户端')
      authorization.value = await window.dongclawDesktop.readPortableAuthorization()
    } catch (error) {
      authorization.value = null
      errorMessage.value = apiErrorMessage(error)
    } finally {
      loading.value = false
    }
  }

  async function loadStorage(): Promise<void> {
    const connection = useConnectionStore()
    try {
      storage.value = await getStorageBreakdown()
      connection.recordRequestOutcome(null)
    } catch (error) {
      storage.value = null
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    }
  }

  async function loadSafeExitPrecheck(): Promise<void> {
    const connection = useConnectionStore()
    try {
      safeExit.value = await precheckSafeExit()
      connection.recordRequestOutcome(null)
    } catch (error) {
      safeExit.value = null
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    }
  }

  return {
    binding,
    authorization,
    storage,
    safeExit,
    writeState,
    loading,
    errorMessage,
    writing,
    canExitSafely,
    statusLabel,
    setWriteState,
    refreshWriteState,
    loadBinding,
    loadAuthorization,
    loadStorage,
    loadSafeExitPrecheck,
  }
})
