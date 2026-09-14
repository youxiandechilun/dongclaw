<script setup lang="ts">
/** 账号资料与登录方式。U 盘状态来自本机；头像只能选择管理员头像库。 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { LoginMethodCatalog } from '../../../api/contract/auth'
import type { AccountSecurityOverview, AvatarLibrary } from '../../../api/contract/settings'
import { apiErrorMessage } from '../../../api/core/errors'
import { getAvatarLibrary } from '../../../api/modules/avatar'
import { getLoginMethods, sendVerificationCode } from '../../../api/modules/auth'
import { getAccountSecurity, updateAccountAvatar, updateAccountPhone } from '../../../api/modules/settings'
import { useDeviceStore } from '../../../stores/device-store'
import { useSessionStore } from '../../../stores/session-store'
import AssistantAvatar from '../../components/shared/AssistantAvatar.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'

const router = useRouter()
const device = useDeviceStore()
const session = useSessionStore()

const account = ref<AccountSecurityOverview | null>(null)
const catalog = ref<LoginMethodCatalog | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)
const actionError = ref<string | null>(null)
const actionHint = ref<string | null>(null)

const avatarOpen = ref(false)
const avatarLibrary = ref<AvatarLibrary | null>(null)
const avatarLoading = ref(false)
const avatarSaving = ref(false)
const selectedAvatarId = ref<string | null>(null)

const phoneOpen = ref(false)
const phoneNumber = ref('')
const verificationCode = ref('')
const codeSending = ref(false)
const phoneSaving = ref(false)

const phoneEnabled = computed(() =>
  catalog.value?.options.some((option) => option.method === 'PHONE_CODE' && option.enabled) === true)
const wechatEnabled = computed(() =>
  catalog.value?.options.some((option) => option.method === 'WECHAT_QR' && option.enabled) === true)
const phoneValid = computed(() => /^1[3-9][0-9]{9}$/.test(phoneNumber.value.trim()))
const phonePurpose = computed(() => account.value?.maskedPhoneNumber ? 'CHANGE_PHONE' : 'BIND_PHONE')

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    const [overview, methods] = await Promise.all([getAccountSecurity(), getLoginMethods()])
    account.value = overview
    catalog.value = methods
    await device.loadAuthorization()
  } catch (error) {
    account.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function openAvatarPicker(): Promise<void> {
  avatarOpen.value = true
  actionError.value = null
  if (avatarLibrary.value) return
  avatarLoading.value = true
  try {
    avatarLibrary.value = await getAvatarLibrary()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    avatarLoading.value = false
  }
}

async function saveAvatar(): Promise<void> {
  if (!selectedAvatarId.value) return
  avatarSaving.value = true
  actionError.value = null
  actionHint.value = null
  try {
    account.value = await updateAccountAvatar({ avatarResourceId: selectedAvatarId.value })
    if (session.profile) session.updateProfile({ ...session.profile, avatarUrl: account.value.avatarUrl })
    avatarOpen.value = false
    actionHint.value = '头像已更新。'
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    avatarSaving.value = false
  }
}

async function sendPhoneCode(): Promise<void> {
  if (!phoneEnabled.value || !phoneValid.value) return
  codeSending.value = true
  actionError.value = null
  try {
    await sendVerificationCode({
      phoneNumber: phoneNumber.value.trim(),
      purpose: phonePurpose.value,
    })
    actionHint.value = '验证码已发送，请查看短信。'
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    codeSending.value = false
  }
}

async function savePhone(): Promise<void> {
  if (!phoneValid.value || !/^[0-9]{4,8}$/.test(verificationCode.value.trim())) return
  phoneSaving.value = true
  actionError.value = null
  actionHint.value = null
  try {
    account.value = await updateAccountPhone({
      phoneNumber: phoneNumber.value.trim(),
      verificationCode: verificationCode.value.trim(),
    })
    if (session.profile) {
      session.updateProfile({ ...session.profile, maskedPhoneNumber: account.value.maskedPhoneNumber })
    }
    phoneOpen.value = false
    phoneNumber.value = ''
    verificationCode.value = ''
    actionHint.value = '手机号已更新。'
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    phoneSaving.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="account">
    <PageHeader title="账号与安全" description="管理头像与登录方式；U 盘授权不绑定账号" />

    <div class="account__body dc-scroll">
      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!account" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <section class="account__profile">
          <AssistantAvatar :url="account.avatarUrl" :name="account.nickname" :size="56" />
          <span class="account__profile-meta">
            <strong class="account__nickname">{{ account.nickname }}</strong>
            <span class="dc-hint">头像只能从管理员维护的头像库选择</span>
          </span>
          <button class="dc-button dc-button--outlined" type="button" @click="openAvatarPicker">
            更换头像
          </button>
        </section>

        <section v-if="avatarOpen" class="account__editor" aria-label="选择头像">
          <div class="dc-row">
            <strong class="dc-grow">选择平台头像</strong>
            <button class="dc-button dc-button--text" type="button" @click="avatarOpen = false">收起</button>
          </div>
          <p v-if="avatarLoading" class="dc-row"><span class="dc-spinner" aria-hidden="true" />正在加载头像库</p>
          <RequestState
            v-else-if="avatarLibrary && avatarLibrary.resources.length === 0"
            state="empty"
            empty-title="头像库暂无可用头像"
            empty-description="请先由管理员在头像库发布头像。"
          />
          <div v-else-if="avatarLibrary" class="account__avatars">
            <button
              v-for="avatar in avatarLibrary.resources"
              :key="avatar.resourceId"
              class="account__avatar-option"
              :class="{ 'account__avatar-option--active': selectedAvatarId === avatar.resourceId }"
              type="button"
              :aria-pressed="selectedAvatarId === avatar.resourceId"
              :title="avatar.label"
              @click="selectedAvatarId = avatar.resourceId"
            >
              <img :src="avatar.url" :alt="avatar.label" />
            </button>
          </div>
          <button
            class="dc-button dc-button--primary"
            type="button"
            :disabled="!selectedAvatarId || avatarSaving"
            @click="saveAvatar"
          >
            <span v-if="avatarSaving" class="dc-spinner" aria-hidden="true" />保存头像
          </button>
        </section>

        <section class="account__section">
          <h2>登录方式</h2>
          <div class="account__row">
            <span class="account__row-copy">
              <strong>手机号</strong>
              <span class="dc-hint">{{ account.maskedPhoneNumber ?? '未绑定手机号' }}</span>
            </span>
            <button
              class="dc-button dc-button--text"
              type="button"
              :disabled="!phoneEnabled"
              @click="phoneOpen = !phoneOpen"
            >
              {{ phoneEnabled ? (account.maskedPhoneNumber ? '更换手机号' : '绑定手机号') : '短信服务未配置' }}
            </button>
          </div>
          <div v-if="phoneOpen" class="account__phone-form">
            <label class="dc-field">
              <span class="dc-label">新手机号</span>
              <input v-model="phoneNumber" class="dc-input" type="tel" maxlength="11" inputmode="numeric" />
            </label>
            <label class="dc-field">
              <span class="dc-label">验证码</span>
              <span class="dc-row">
                <input v-model="verificationCode" class="dc-input dc-grow" maxlength="8" inputmode="numeric" />
                <button class="dc-button dc-button--outlined" type="button" :disabled="!phoneValid || codeSending" @click="sendPhoneCode">
                  获取验证码
                </button>
              </span>
            </label>
            <button class="dc-button dc-button--primary" type="button" :disabled="phoneSaving || !phoneValid || verificationCode.length < 4" @click="savePhone">
              <span v-if="phoneSaving" class="dc-spinner" aria-hidden="true" />确认绑定
            </button>
          </div>

          <div class="account__row">
            <span class="account__row-copy">
              <strong>微信</strong>
              <span class="dc-hint">
                {{ account.wechatBound ? (account.wechatMaskedNickname ?? '已绑定') : '未绑定微信' }}
              </span>
            </span>
            <button class="dc-button dc-button--text" type="button" disabled>
              {{ wechatEnabled ? '微信绑定接口尚未提供' : '微信服务未配置' }}
            </button>
          </div>
        </section>

        <section class="account__section">
          <h2>当前 U 盘</h2>
          <div class="account__row">
            <span class="account__row-copy">
              <strong>{{ device.authorization?.authorized ? '授权有效' : '授权未通过' }}</strong>
              <span class="dc-hint">
                {{ device.authorization?.licenseId ?? device.authorization?.failureReason ?? '等待本地检测' }}
              </span>
            </span>
            <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'device-management' })">
              查看当前 U 盘
            </button>
          </div>
        </section>

        <p v-if="actionHint" class="dc-hint" role="status">{{ actionHint }}</p>
        <p v-if="actionError" class="dc-hint dc-hint--danger" role="alert">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.account { display: grid; min-height: 0; grid-template-rows: auto minmax(0, 1fr); }
.account__body {
  display: grid;
  max-width: 720px;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}
.account__profile { display: flex; min-width: 0; align-items: center; gap: var(--dc-space-3); }
.account__profile-meta, .account__row-copy { display: grid; min-width: 0; flex: 1; gap: 2px; }
.account__nickname { font-size: var(--dc-text-lg); overflow-wrap: anywhere; }
.account__editor {
  display: grid;
  justify-items: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-4);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-sub);
}
.account__avatars { display: grid; width: 100%; gap: var(--dc-space-2); grid-template-columns: repeat(auto-fill, 64px); }
.account__avatar-option {
  overflow: hidden;
  width: 64px;
  height: 64px;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 50%;
  background: var(--dc-surface);
  cursor: pointer;
}
.account__avatar-option--active { border-color: var(--dc-accent); box-shadow: var(--dc-shadow-focus); }
.account__avatar-option img { width: 100%; height: 100%; object-fit: cover; }
.account__section { display: grid; gap: 0; }
.account__section h2 { margin: 0 0 var(--dc-space-2); font-size: var(--dc-text-md); }
.account__row {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--dc-space-4);
  padding: var(--dc-space-3) 0;
  border-bottom: 1px solid var(--dc-border);
}
.account__phone-form {
  display: grid;
  max-width: 420px;
  justify-items: start;
  gap: var(--dc-space-3);
  padding: var(--dc-space-4) 0;
}
.account__phone-form .dc-field { width: 100%; }
</style>
