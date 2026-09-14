<script setup lang="ts">
/** 登录方式共享同一个稳定页面骨架，默认展示手机号验证码登录。 */
import { computed, onMounted, ref } from 'vue'
import type { LoginMethodCatalog } from '../../../api/contract/auth'
import { authEndpoints } from '../../../api/endpoints'
import { getLoginMethods } from '../../../api/modules/auth'
import LoginMethodTabs from '../../components/auth/LoginMethodTabs.vue'
import PhoneLoginPanel from '../../components/auth/PhoneLoginPanel.vue'
import WechatLoginPanel from '../../components/auth/WechatLoginPanel.vue'
import type { LoginAvailability, LoginMethodView } from '../../components/auth/login-panel'
import DevelopmentEntry from '../../components/shared/DevelopmentEntry.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import GateLayout from '../../layouts/GateLayout.vue'

const props = withDefaults(defineProps<{ readonly initialMethod?: LoginMethodView }>(), { initialMethod: 'phone' })

const catalog = ref<LoginMethodCatalog | null>(null)
const catalogFailed = ref(false)
const catalogLoading = ref(true)
const activeMethod = ref<LoginMethodView>(props.initialMethod)

const activeEndpoint = computed(() =>
  activeMethod.value === 'phone' ? authEndpoints.loginMethods : authEndpoints.wechatQrCode,
)

function availability(method: 'PHONE_CODE' | 'WECHAT_QR'): LoginAvailability {
  if (catalogLoading.value) return 'loading'
  if (catalogFailed.value || catalog.value === null) return 'unknown'
  return catalog.value.options.some((option) => option.method === method && option.enabled)
    ? 'available'
    : 'unavailable'
}

const phoneAvailability = computed(() => availability('PHONE_CODE'))
const wechatAvailability = computed(() => availability('WECHAT_QR'))
const developmentLoginEnabled = computed(() => catalog.value?.developmentLoginEnabled === true)
const configuredLoginUnavailable = computed(() =>
  phoneAvailability.value === 'unavailable' && wechatAvailability.value === 'unavailable')

async function loadCatalog(): Promise<void> {
  catalogLoading.value = true
  catalogFailed.value = false
  try {
    catalog.value = await getLoginMethods()
  } catch {
    catalog.value = null
    catalogFailed.value = true
  } finally {
    catalogLoading.value = false
  }
}

onMounted(() => void loadCatalog())
</script>

<template>
  <GateLayout
    title="登录 dongclaw"
    subtitle="登录方式由服务端配置下发"
    :width="640"
    body-height="clamp(420px, calc(100vh - 280px), 486px)"
    :show-compact-logo="false"
  >
    <EndpointNotice :method="activeMethod === 'phone' ? 'GET' : 'POST'" :endpoint="activeEndpoint" />
    <div class="login-flow">
      <LoginMethodTabs :active="activeMethod" @select="activeMethod = $event" />

      <div class="login-stage">
        <PhoneLoginPanel v-if="activeMethod === 'phone'" :availability="phoneAvailability" />
        <WechatLoginPanel v-else :availability="wechatAvailability" />
      </div>
    </div>

    <template #footer>
      <p v-if="configuredLoginUnavailable && developmentLoginEnabled" class="login-dev-note">
        短信验证码和微信扫码尚未配置，可使用开发者测试登录继续验证客户端。
      </p>
      <DevelopmentEntry target-name="workspace" :enabled="developmentLoginEnabled" />
    </template>
  </GateLayout>
</template>

<style scoped>
.login-flow {
  display: grid;
  height: 100%;
  min-height: 0;
  gap: var(--dc-space-4);
  grid-template-rows: 50px minmax(0, 1fr);
}

.login-stage {
  display: grid;
  min-height: 0;
}

.login-dev-note {
  margin: 0 0 var(--dc-space-3);
  color: var(--dc-text-sub);
  font-size: 13px;
  line-height: 1.6;
  text-align: center;
}
</style>
