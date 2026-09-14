<script setup lang="ts">
import { ChatDotRound } from '@element-plus/icons-vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { WechatQrCode, WechatScanState } from '../../../api/contract/auth'
import { apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { createWechatQrCode, getWechatQrStatus } from '../../../api/modules/auth'
import { useSessionStore } from '../../../stores/session-store'
import { formatDateTime } from '../../utils/format'
import QrCodeFrame from '../shared/QrCodeFrame.vue'
import type { LoginAvailability } from './login-panel'

const props = defineProps<{ readonly availability: LoginAvailability }>()

const router = useRouter()
const session = useSessionStore()
const qrCode = ref<WechatQrCode | null>(null)
const scanState = ref<WechatScanState | null>(null)
const loading = ref(false)
const errorMessage = ref<string | null>(null)
let subscription: LiveSubscription | null = null
let initialized = false

const stateText = computed(() => {
  switch (scanState.value) {
    case 'WAITING_SCAN': return '等待扫码'
    case 'SCANNED': return '已扫码，请在手机上确认'
    case 'CONFIRMED': return '已确认，正在进入'
    case 'EXPIRED': return '二维码已过期，请刷新'
    case 'CANCELLED': return '已在手机上取消'
    default: return null
  }
})
const busy = computed(() => scanState.value === 'WAITING_SCAN' || scanState.value === 'SCANNED')
const unavailable = computed(() => props.availability === 'unavailable' || props.availability === 'unknown')

function stopWatching(): void {
  subscription?.stop()
  subscription = null
}

async function refreshQrCode(): Promise<void> {
  stopWatching()
  qrCode.value = null
  scanState.value = null
  errorMessage.value = null
  if (unavailable.value) {
    errorMessage.value = '微信扫码登录尚未配置，请完成微信开放平台配置后再试。'
    return
  }
  loading.value = true
  try {
    qrCode.value = await createWechatQrCode()
    watchScan(qrCode.value.qrCodeId)
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function watchScan(qrCodeId: string): void {
  subscription = subscribeLive({
    pollOnce: (signal) => getWechatQrStatus(qrCodeId, signal),
    isTerminal: (state) => state === 'CONFIRMED' || state === 'EXPIRED' || state === 'CANCELLED',
    onUpdate: (result) => {
      scanState.value = result.state
      if (result.state !== 'CONFIRMED' || !result.payload) return
      session.startAuthenticatedSession(result.payload.session)
      const profile = result.payload.session.profile
      if (!profile.profileCompleted) void router.replace({ name: 'register-profile' })
      else void router.replace({ name: 'workspace' })
    },
    onError: () => {
      errorMessage.value = '扫码状态暂时无法更新，请刷新二维码后重试。'
    },
  })
}

function initializeWhenReady(availability: LoginAvailability): void {
  if (availability === 'loading' || initialized) return
  initialized = true
  void refreshQrCode()
}

watch(() => props.availability, initializeWhenReady)
onMounted(() => initializeWhenReady(props.availability))
onUnmounted(stopWatching)
</script>

<template>
  <section class="wechat-login" aria-label="微信扫码登录">
    <div v-if="availability === 'loading' || loading" class="wechat-login__state" role="status" aria-live="polite">
      <span class="dc-spinner" aria-hidden="true" />
      <span>正在读取微信登录配置…</span>
    </div>

    <div v-else-if="unavailable" class="wechat-login__unavailable">
      <span class="wechat-login__icon" aria-hidden="true"><ChatDotRound /></span>
      <p class="dc-panel-title">微信扫码登录尚未配置</p>
      <p class="dc-hint">完成微信开放平台 AppID、AppSecret 和 HTTPS 回调地址配置后即可使用。</p>
    </div>

    <QrCodeFrame
      v-else
      :image-url="qrCode?.qrCodeImageUrl ?? null"
      caption="请使用微信扫一扫登录"
      :validity-text="qrCode ? `有效期至 ${formatDateTime(qrCode.expiresAt)}` : '二维码由登录服务下发'"
      :state-text="stateText"
      :busy="busy"
      :size="220"
      @refresh="refreshQrCode"
    />

    <p class="wechat-login__message dc-hint dc-hint--danger" role="alert">{{ errorMessage }}</p>
  </section>
</template>

<style scoped>
.wechat-login {
  display: grid;
  min-height: 390px;
  align-content: center;
  justify-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-6);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
  text-align: center;
}

.wechat-login__state {
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
}

.wechat-login__unavailable {
  display: grid;
  max-width: 340px;
  justify-items: center;
  gap: var(--dc-space-3);
}

.wechat-login__icon {
  display: grid;
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: var(--dc-accent-weak);
  color: var(--dc-accent-strong);
  place-items: center;
}

.wechat-login__icon :deep(svg) {
  width: 28px;
  height: 28px;
}

.wechat-login__message {
  min-height: 18px;
}
</style>
