<script setup lang="ts">
/**
 * 检测到当前运行盘的 license.key 未通过本地校验。
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DeviceAuthorizationCheck } from '../../../api/contract/device'
import { apiErrorMessage } from '../../../api/core/errors'
import { checkAuthorization } from '../../../api/modules/device'
import DevelopmentEntry from '../../components/shared/DevelopmentEntry.vue'
import GateLayout from '../../layouts/GateLayout.vue'
import { formatDateTime } from '../../utils/format'

const router = useRouter()
const check = ref<DeviceAuthorizationCheck | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    check.value = await checkAuthorization()
    if (check.value.authorized) void router.replace({ name: 'login' })
  } catch (error) {
    check.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <GateLayout title="当前 U 盘授权未通过" subtitle="授权只由当前 U 盘根目录的 license.key 决定，与账号无关">

    <p v-if="loading" class="dc-row"><span class="dc-spinner" aria-hidden="true" />正在核对授权状态</p>
    <p v-else-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>
    <div v-else-if="check" class="dc-card dc-card--flat">
      <p>当前状态：{{ check.status }}</p>
      <p class="dc-hint">核对时间 {{ formatDateTime(check.checkedAt) }}</p>
    </div>

    <button class="dc-button dc-button--primary dc-button--block" type="button" @click="router.push({ name: 'boot-self-check' })">
      返回启动自检
    </button>
    <button class="dc-button dc-button--text dc-button--block" type="button" @click="load">重新检测</button>

    <template #footer>
      <DevelopmentEntry target-name="workspace" />
    </template>
  </GateLayout>
</template>
