/* auth 域真实接口：登录、刷新、注册与退出。 */

import type {
  AuthSession,
  CompleteRegistrationRequest,
  LoginMethodCatalog,
  PhoneLoginRequest,
  RefreshTokenRequest,
  SendVerificationCodeRequest,
  SendVerificationCodeResult,
  UserProfile,
  WechatQrCode,
  WechatScanPoll,
} from '../contract/auth'
import { authEndpoints } from '../endpoints'
import { request } from '../core/http'

export const getLoginMethods = (): Promise<LoginMethodCatalog> =>
  request<LoginMethodCatalog>(authEndpoints.loginMethods)

export const sendVerificationCode = (
  body: SendVerificationCodeRequest,
): Promise<SendVerificationCodeResult> =>
  request<SendVerificationCodeResult, SendVerificationCodeRequest>(authEndpoints.sendVerificationCode, {
    method: 'POST',
    body,
  })

export const loginByPhone = (body: PhoneLoginRequest): Promise<AuthSession> =>
  request<AuthSession, PhoneLoginRequest>(authEndpoints.phoneLogin, { method: 'POST', body })

/** 仅由开发构建中的显式入口调用，后端生产环境不会注册该接口。 */
export const loginDevelopmentUser = (): Promise<AuthSession> =>
  request<AuthSession>(authEndpoints.developmentLogin, { method: 'POST' })

export const createWechatQrCode = (): Promise<WechatQrCode> =>
  request<WechatQrCode>(authEndpoints.wechatQrCode, { method: 'POST' })

/** 扫码结果轮询，配合 subscribeLive 使用，后续可替换为 WSS 推送。 */
export const getWechatQrStatus = (qrCodeId: string, signal?: AbortSignal): Promise<WechatScanPoll> =>
  request<WechatScanPoll>(authEndpoints.wechatQrStatus(qrCodeId), { signal })

export const completeRegistration = (body: CompleteRegistrationRequest): Promise<UserProfile> =>
  request<UserProfile, CompleteRegistrationRequest>(authEndpoints.completeRegistration, {
    method: 'POST',
    body,
  })

export const refreshSession = (body: RefreshTokenRequest): Promise<AuthSession> =>
  request<AuthSession, RefreshTokenRequest>(authEndpoints.refresh, { method: 'POST', body })

export const logout = (): Promise<void> => request<void>(authEndpoints.logout, { method: 'POST' })

export const getCurrentUser = (): Promise<UserProfile> => request<UserProfile>(authEndpoints.currentUser)
