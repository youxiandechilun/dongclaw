/* settings 域真实接口：偏好、隐私、存储与通知。 */

import type {
  AccountSecurityOverview,
  ClearTemporaryFilesResult,
  NotificationItem,
  PrivacyOptions,
  SafeExitPrecheck,
  TemporaryStorageUsage,
  UpdateAccountAvatarRequest,
  UpdateAccountPhoneRequest,
  UpdatePreferencesRequest,
  UserPreferences,
} from '../contract/settings'
import { settingsEndpoints } from '../endpoints'
import { request } from '../core/http'
import { ClientApiError } from '../core/errors'

function desktopRequired() {
  const desktop = window.dongclawDesktop
  if (desktop) return desktop
  throw new ClientApiError({
    message: '当前不是 dongclaw Windows 客户端，无法管理 U 盘本地存储。',
    status: 0,
    code: 'CLIENT_DESKTOP_BRIDGE_UNAVAILABLE',
  })
}

export const getPreferences = (): Promise<UserPreferences> =>
  request<UserPreferences>(settingsEndpoints.preferences)

export const updatePreferences = (body: UpdatePreferencesRequest): Promise<UserPreferences> =>
  request<UserPreferences, UpdatePreferencesRequest>(settingsEndpoints.updatePreferences, {
    method: 'PATCH',
    body,
  })

export const getPrivacyOptions = (): Promise<PrivacyOptions> =>
  request<PrivacyOptions>(settingsEndpoints.privacy)

export const getAccountSecurity = (): Promise<AccountSecurityOverview> =>
  request<AccountSecurityOverview>(settingsEndpoints.accountSecurity)

export const updateAccountAvatar = (
  body: UpdateAccountAvatarRequest,
): Promise<AccountSecurityOverview> => request<AccountSecurityOverview, UpdateAccountAvatarRequest>(
  settingsEndpoints.profileAvatar,
  { method: 'PATCH', body },
)

export const updateAccountPhone = (
  body: UpdateAccountPhoneRequest,
): Promise<AccountSecurityOverview> => request<AccountSecurityOverview, UpdateAccountPhoneRequest>(
  settingsEndpoints.profilePhone,
  { method: 'PATCH', body },
)

export const getTemporaryStorageUsage = (): Promise<TemporaryStorageUsage> =>
  desktopRequired().readPortableTemporaryStorage()

export const clearTemporaryFiles = (_idempotencyKey: string): Promise<ClearTemporaryFilesResult> =>
  desktopRequired().clearPortableTemporaryStorage()

/** 写入中不允许直接退出，由后端与本地写入状态共同判定。 */
export const precheckSafeExit = (): Promise<SafeExitPrecheck> =>
  request<SafeExitPrecheck>(settingsEndpoints.safeExitPrecheck)

export const requestPersonalDataExport = (idempotencyKey: string): Promise<void> =>
  request<void>(settingsEndpoints.exportPersonalData, { method: 'POST', idempotencyKey })

export const requestAccountCancellation = (reason: string, idempotencyKey: string): Promise<void> =>
  request<void, { readonly reason: string }>(settingsEndpoints.requestCancellation, {
    method: 'POST',
    body: { reason },
    idempotencyKey,
  })

export const getNotifications = (category?: string): Promise<readonly NotificationItem[]> =>
  request<readonly NotificationItem[]>(settingsEndpoints.notifications, { query: { category } })

export const markAllNotificationsRead = (): Promise<void> =>
  request<void>(settingsEndpoints.markNotificationsRead, { method: 'POST' })
