<script setup lang="ts">
/**
 * 渠道绑定扫码与确认（产品第 11 章）。
 *
 * 二维码、步骤说明、安全提示、脱敏身份全部由服务端下发。
 * 绑定要用户在客户端二次确认身份，避免扫错账号被静默绑定。
 */
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type {
  ChannelBindingIdentity,
  ChannelBindingQr,
  ChannelBindingState,
} from '../../../api/contract/channel'
import { apiErrorMessage } from '../../../api/core/errors'
import type { LiveSubscription } from '../../../api/core/live-channel'
import { subscribeLive } from '../../../api/core/live-channel'
import { confirmBinding, createBindingQr, getBindingStatus } from '../../../api/modules/channel'
import PageHeader from '../../components/shared/PageHeader.vue'
import QrCodeFrame from '../../components/shared/QrCodeFrame.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()

const channelId = computed(() => String(route.params.channelId))
const qr = ref<ChannelBindingQr | null>(null)
const bindingState = ref<ChannelBindingState | null>(null)
const identity = ref<ChannelBindingIdentity | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const actionError = ref<string | null>(null)
const confirming = ref(false)
let subscription: LiveSubscription | null = null

const TERMINAL: readonly ChannelBindingState[] = ['BOUND', 'EXPIRED', 'CANCELLED', 'FAILED']

const stateText: Readonly<Record<ChannelBindingState, string>> = {
  WAITING_SCAN: '等待扫码',
  SCANNED: '已扫码，等待你在客户端确认',
  WAITING_CONFIRMATION: '等待确认',
  BOUND: '绑定成功',
  EXPIRED: '二维码已过期',
  CANCELLED: '已取消',
  FAILED: '绑定失败',
}

const expired = computed(() => bindingState.value === 'EXPIRED')
const needsConfirmation = computed(
  () => bindingState.value === 'SCANNED' || bindingState.value === 'WAITING_CONFIRMATION',
)

function stopWatching(): void {
  subscription?.stop()
  subscription = null
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  actionError.value = null
  bindingState.value = null
  identity.value = null
  stopWatching()
  try {
    const created = await createBindingQr({ channelId: channelId.value }, newIdempotencyKey())
    qr.value = created
    subscription = subscribeLive<ChannelBindingState, ChannelBindingIdentity>({
      pollOnce: (signal) => getBindingStatus(created.bindingSessionId, signal),
      isTerminal: (next) => TERMINAL.includes(next),
      onUpdate: (result) => {
        bindingState.value = result.state
        if (result.payload) identity.value = result.payload
      },
      onError: (error) => {
        actionError.value = error.message
      },
    })
  } catch (error) {
    qr.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function resolve(confirmed: boolean): Promise<void> {
  const session = qr.value
  if (!session) return
  confirming.value = true
  actionError.value = null
  try {
    await confirmBinding({ bindingSessionId: session.bindingSessionId, confirmed })
    if (!confirmed) {
      stopWatching()
      void router.replace({ name: 'channel-list' })
    }
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    confirming.value = false
  }
}

onMounted(() => void load())
onUnmounted(stopWatching)
</script>

<template>
  <div class="bind">
    <PageHeader :title="qr ? `连接 ${qr.platformLabel}` : '连接手机渠道'" description="用手机上的对应 App 扫描二维码" />

    <div class="bind__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!qr" state="error" :message="loadError" @retry="load" />

      <template v-else-if="bindingState === 'BOUND'">
        <section class="bind__result">
          <p class="bind__result-title">绑定成功</p>
          <p v-if="identity" class="dc-hint">
            {{ identity.maskedNickname }} · {{ identity.maskedAccountTail }}
          </p>
          <button
            class="dc-button dc-button--primary"
            type="button"
            @click="router.replace({ name: 'channel-list' })"
          >
            完成
          </button>
        </section>
      </template>

      <template v-else>
        <QrCodeFrame
          :image-url="expired ? null : qr.qrCodeImageUrl"
          :state-text="bindingState ? stateText[bindingState] : '正在等待扫码'"
          :busy="!expired && !needsConfirmation"
          :size="220"
          @refresh="load"
        />

        <ol v-if="qr.steps.length > 0" class="bind__steps">
          <li v-for="(step, index) in qr.steps" :key="step" class="dc-hint">{{ index + 1 }}. {{ step }}</li>
        </ol>

        <p class="dc-hint dc-hint--clay">{{ qr.securityNote }}</p>

        <section v-if="needsConfirmation" class="dc-card bind__confirm">
          <p class="dc-panel-title">确认要绑定这个账号吗</p>
          <p v-if="identity" class="dc-hint">
            {{ identity.maskedNickname }} · {{ identity.maskedAccountTail }}
          </p>
          <div class="dc-row bind__confirm-actions">
            <button
              class="dc-button dc-button--text"
              type="button"
              :disabled="confirming"
              @click="resolve(false)"
            >
              不是我
            </button>
            <button
              class="dc-button dc-button--primary"
              type="button"
              :disabled="confirming"
              @click="resolve(true)"
            >
              <span v-if="confirming" class="dc-spinner" aria-hidden="true" />
              确认绑定
            </button>
          </div>
        </section>

        <p v-if="bindingState === 'FAILED' || bindingState === 'CANCELLED'" class="dc-hint dc-hint--danger">
          {{ stateText[bindingState] }}
        </p>
        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.bind {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.bind__body {
  display: grid;
  justify-items: center;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-8) var(--dc-space-6);
  text-align: center;
}

.bind__steps {
  display: grid;
  gap: 2px;
  text-align: left;
}

.bind__confirm {
  display: grid;
  gap: var(--dc-space-2);
  justify-items: center;
}

.bind__confirm-actions {
  margin-top: var(--dc-space-1);
}

.bind__result {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-8) var(--dc-space-4);
}

.bind__result-title {
  font-size: var(--dc-text-lg);
  font-weight: 600;
}
</style>
