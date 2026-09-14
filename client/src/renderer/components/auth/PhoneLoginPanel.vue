<script setup lang="ts">
import { computed, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { getRequiredAgreements } from '../../../api/modules/agreement'
import { loginByPhone, sendVerificationCode } from '../../../api/modules/auth'
import { useSessionStore } from '../../../stores/session-store'
import { formatCountdown } from '../../utils/format'
import type { LoginAvailability } from './login-panel'

const props = defineProps<{ readonly availability: LoginAvailability }>()

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const phoneNumber = ref('')
const verificationCode = ref('')
const agreementsAccepted = ref(false)
const resendSeconds = ref<number | null>(null)
const maskedPhone = ref<string | null>(null)
const sending = ref(false)
const submitting = ref(false)
const formError = ref<string | null>(null)

let resendTimer: ReturnType<typeof setInterval> | null = null

const normalizedPhone = computed(() => phoneNumber.value.trim())
const phoneIsValid = computed(() => /^1[3-9]\d{9}$/.test(normalizedPhone.value))
const canSendCode = computed(
  () => phoneIsValid.value && !sending.value && resendSeconds.value === null && props.availability !== 'loading',
)
const canSubmit = computed(
  () => phoneIsValid.value && verificationCode.value.trim().length === 6 && agreementsAccepted.value && !submitting.value,
)
const availabilityMessage = computed(() => {
  if (props.availability === 'loading') return '正在读取登录服务配置…'
  if (props.availability === 'unavailable') return '手机号验证码服务尚未配置，配置完成后即可获取验证码。'
  if (props.availability === 'unknown') return '暂时无法读取登录配置，仍可重新尝试获取验证码。'
  return null
})

function startResendCountdown(seconds: number): void {
  resendSeconds.value = seconds
  if (resendTimer !== null) clearInterval(resendTimer)
  resendTimer = setInterval(() => {
    if (resendSeconds.value === null || resendSeconds.value <= 1) {
      resendSeconds.value = null
      if (resendTimer !== null) clearInterval(resendTimer)
      return
    }
    resendSeconds.value -= 1
  }, 1000)
}

async function requestCode(): Promise<void> {
  if (!canSendCode.value) return
  sending.value = true
  formError.value = null
  try {
    const result = await sendVerificationCode({ phoneNumber: normalizedPhone.value, purpose: 'LOGIN' })
    maskedPhone.value = result.maskedPhoneNumber
    startResendCountdown(result.resendAfterSeconds)
  } catch (error) {
    formError.value = apiErrorMessage(error)
  } finally {
    sending.value = false
  }
}

async function submit(): Promise<void> {
  if (!canSubmit.value) return
  submitting.value = true
  formError.value = null
  try {
    const required = await getRequiredAgreements()
    const authSession = await loginByPhone({
      phoneNumber: normalizedPhone.value,
      verificationCode: verificationCode.value.trim(),
      acceptedAgreementVersions: required.map((item) => item.version),
    })
    session.startAuthenticatedSession(authSession)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : null
    if (!authSession.profile.profileCompleted) void router.replace({ name: 'register-profile' })
    else if (redirect) void router.replace(redirect)
    else void router.replace({ name: 'workspace' })
  } catch (error) {
    formError.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onUnmounted(() => {
  if (resendTimer !== null) clearInterval(resendTimer)
})
</script>

<template>
  <section class="phone-login" aria-label="手机号验证码登录">
    <p class="phone-login__availability dc-hint" role="status" aria-live="polite">
      {{ availabilityMessage ?? '输入手机号，通过短信验证码安全登录。' }}
    </p>

    <div class="phone-login__fields">
      <label class="dc-field">
        <span class="dc-label">手机号</span>
        <input
          v-model="phoneNumber"
          class="dc-input"
          type="tel"
          inputmode="numeric"
          autocomplete="tel"
          maxlength="11"
          placeholder="请输入 11 位手机号"
        />
      </label>

      <label class="dc-field">
        <span class="dc-label">验证码</span>
        <span class="dc-row phone-login__code-row">
          <input
            v-model="verificationCode"
            class="dc-input dc-grow"
            type="text"
            inputmode="numeric"
            autocomplete="one-time-code"
            maxlength="6"
            placeholder="请输入 6 位验证码"
          />
          <button class="dc-button dc-button--outlined phone-login__code-button" type="button" :disabled="!canSendCode" @click="requestCode">
            <span v-if="sending" class="dc-spinner" aria-hidden="true" />
            {{ resendSeconds === null ? '获取验证码' : formatCountdown(resendSeconds) }}
          </button>
        </span>
        <span v-if="maskedPhone" class="dc-hint">验证码已发送至 {{ maskedPhone }}</span>
      </label>
    </div>

    <div class="phone-login__actions">
      <label class="dc-check">
        <input v-model="agreementsAccepted" type="checkbox" />
        <span class="dc-hint">
          我已阅读并同意
          <button class="dc-button dc-button--text phone-login__agreement" type="button" @click="router.push({ name: 'register-agreements' })">
            用户协议与隐私政策
          </button>
        </span>
      </label>

      <p class="phone-login__message dc-hint dc-hint--danger" role="alert">{{ formError }}</p>

      <button
        class="dc-button dc-button--primary dc-button--block phone-login__submit"
        type="button"
        :disabled="!canSubmit"
        @click="submit"
      >
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        登录
      </button>
    </div>
  </section>
</template>

<style scoped>
.phone-login {
  --phone-login-control-height: clamp(48px, 7.2vh, 56px);

  display: grid;
  width: 100%;
  height: 100%;
  min-height: 0;
  gap: var(--dc-space-4);
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.phone-login__fields {
  display: grid;
  width: 100%;
  min-height: 0;
  align-content: center;
  gap: clamp(var(--dc-space-4), 2.4vh, var(--dc-space-6));
}

.phone-login__fields .dc-field,
.phone-login__code-row {
  width: 100%;
}

.phone-login__fields .dc-input,
.phone-login__code-button {
  height: var(--phone-login-control-height);
}

.phone-login__code-button {
  width: 132px;
  flex: none;
}

.phone-login__actions {
  display: grid;
  gap: var(--dc-space-3);
}

.phone-login__availability,
.phone-login__message {
  min-height: 18px;
}

.phone-login__agreement {
  height: auto;
  padding: 0;
}

.phone-login__actions > .dc-button.phone-login__submit {
  height: var(--phone-login-control-height);
  min-height: var(--phone-login-control-height);
  font-size: var(--dc-text-md);
  font-weight: 650;
}

@media (max-height: 700px) {
  .phone-login {
    gap: var(--dc-space-3);
  }

  .phone-login__fields,
  .phone-login__actions {
    gap: var(--dc-space-3);
  }
}
</style>
