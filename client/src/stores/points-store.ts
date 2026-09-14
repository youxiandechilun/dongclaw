import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { PointsBalance } from '../api/contract/points'
import { apiErrorMessage } from '../api/core/errors'
import { getPointsBalance } from '../api/modules/points'
import { useConnectionStore } from './connection-store'

/**
 * 积分余额，供功能栏底部常驻显示。
 * 未取到余额时显示占位符号而不是 0，避免把请求失败呈现成「余额为零」。
 */
export const usePointsStore = defineStore('points', () => {
  const balance = ref<PointsBalance | null>(null)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  const available = computed(() => balance.value?.availablePoints ?? null)

  async function loadBalance(): Promise<void> {
    const connection = useConnectionStore()
    loading.value = true
    errorMessage.value = null
    try {
      balance.value = await getPointsBalance()
      connection.recordRequestOutcome(null)
    } catch (error) {
      balance.value = null
      errorMessage.value = apiErrorMessage(error)
      connection.recordRequestOutcome(error)
    } finally {
      loading.value = false
    }
  }

  return { balance, loading, errorMessage, available, loadBalance }
})
