<script setup lang="ts">
/**
 * 开发跳过入口。只出现在会阻断页面走查的关卡页：
 * 启动自检、无 U 盘、未授权 U 盘、登录、绑定设备。
 *
 * 它调用仅开发环境开放的后端接口，登录数据库示例用户并取得真实访问令牌。
 *
 * 开发构建可由 VITE_DC_DEV_LOGIN 控制；打包客户端由服务端登录方式目录显式下发。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { getLoginMethods, loginDevelopmentUser } from '../../../api/modules/auth'
import { useSessionStore } from '../../../stores/session-store'

const props = withDefaults(defineProps<{
  readonly targetName?: string
  readonly enabled?: boolean
}>(), { targetName: 'workspace', enabled: undefined })

const router = useRouter()
const session = useSessionStore()
const submitting = ref(false)
const errorMessage = ref<string | null>(null)
const serviceEnabled = ref(false)

const enabled = computed(() => props.enabled
  ?? (import.meta.env.DEV
    ? import.meta.env.VITE_DC_DEV_LOGIN !== 'false'
    : serviceEnabled.value))

async function loadServiceAvailability(): Promise<void> {
  if (props.enabled !== undefined || import.meta.env.DEV) return
  try {
    serviceEnabled.value = (await getLoginMethods()).developmentLoginEnabled
  } catch {
    serviceEnabled.value = false
  }
}

onMounted(() => void loadServiceAvailability())

async function enterDevelopmentSession(): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  errorMessage.value = null
  try {
    const authSession = await loginDevelopmentUser()
    session.startDevelopmentSession(authSession)
    await router.push({ name: props.targetName })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div v-if="enabled" class="dev-entry">
    <button
      class="dc-button dc-button--outlined dc-button--block"
      type="button"
      :disabled="submitting"
      @click="enterDevelopmentSession"
    >
      <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
      开发者测试登录
    </button>
    <p class="dc-hint">仅在后端显式开启开发登录时可用，登录数据库中的真实示例用户。</p>
    <p v-if="errorMessage" class="dc-hint dc-hint--danger" role="alert">{{ errorMessage }}</p>
  </div>
</template>

<style scoped>
.dev-entry {
  display: grid;
  gap: var(--dc-space-2);
  padding-top: var(--dc-space-4);
  border-top: 1px dashed var(--dc-border);
  text-align: center;
}
</style>
