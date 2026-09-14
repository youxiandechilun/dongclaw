import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { AuthSession, UserProfile } from '../api/contract/auth'
import { registerSessionBridge } from '../api/core/session-bridge'

/**
 * 登录会话。
 *
 * 'development' 表示通过仅开发环境开放的后端入口登录数据库示例用户；
 * 与普通登录一样持有真实访问令牌和用户资料，只额外保留来源标记。
 * 令牌只存在运行内存，不写 localStorage、sessionStorage 与 Cookie，刷新即失效。
 */
export type SessionMode = 'none' | 'development' | 'authenticated'

export const useSessionStore = defineStore('session', () => {
  const mode = ref<SessionMode>('none')
  const accessToken = ref<string | null>(null)
  const refreshToken = ref<string | null>(null)
  const expiresAt = ref<string | null>(null)
  const profile = ref<UserProfile | null>(null)

  const hasSession = computed(() => mode.value !== 'none')
  const isDevelopmentSession = computed(() => mode.value === 'development')
  const isAuthenticated = computed(() => mode.value !== 'none')

  function startDevelopmentSession(session: AuthSession): void {
    mode.value = 'development'
    accessToken.value = session.accessToken
    refreshToken.value = session.refreshToken
    expiresAt.value = session.expiresAt
    profile.value = session.profile
  }

  function startAuthenticatedSession(session: AuthSession): void {
    mode.value = 'authenticated'
    accessToken.value = session.accessToken
    refreshToken.value = session.refreshToken
    expiresAt.value = session.expiresAt
    profile.value = session.profile
  }

  function updateProfile(next: UserProfile): void {
    profile.value = next
  }

  function clearSession(): void {
    mode.value = 'none'
    accessToken.value = null
    refreshToken.value = null
    expiresAt.value = null
    profile.value = null
  }

  return {
    mode,
    accessToken,
    refreshToken,
    expiresAt,
    profile,
    hasSession,
    isDevelopmentSession,
    isAuthenticated,
    startDevelopmentSession,
    startAuthenticatedSession,
    updateProfile,
    clearSession,
  }
})

/** 把令牌读取与 401 登出接到传输层，避免 api 直接依赖 store。 */
export function connectSessionBridge(): void {
  const session = useSessionStore()
  registerSessionBridge({
    readAccessToken: () => session.accessToken,
    onUnauthorized: () => {
      if (session.hasSession) session.clearSession()
    },
  })
}
