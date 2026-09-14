/* device 域真实接口：U 盘授权绑定。 */

import type {
  BindDeviceRequest,
  DeviceAuthorizationCheck,
  DeviceBinding,
  DeviceBindingConflict,
  DeviceStorageBreakdown,
  LoginDeviceRecord,
  UnbindDeviceRequest,
} from '../contract/device'
import { deviceEndpoints } from '../endpoints'
import { request } from '../core/http'
import { ClientApiError } from '../core/errors'

export const getCurrentBinding = (): Promise<DeviceBinding> =>
  request<DeviceBinding>(deviceEndpoints.currentBinding)

/** 绑定为不可重复操作，必须携带幂等键。 */
export const bindDevice = (body: BindDeviceRequest, idempotencyKey: string): Promise<DeviceBinding> =>
  request<DeviceBinding, BindDeviceRequest>(deviceEndpoints.bind, {
    method: 'POST',
    body,
    idempotencyKey,
  })

export const unbindDevice = (body: UnbindDeviceRequest, idempotencyKey: string): Promise<void> =>
  request<void, UnbindDeviceRequest>(deviceEndpoints.unbind, { method: 'POST', body, idempotencyKey })

export const getBindingConflict = (): Promise<DeviceBindingConflict> =>
  request<DeviceBindingConflict>(deviceEndpoints.conflict)

export const checkAuthorization = async (): Promise<DeviceAuthorizationCheck> => {
  const desktop = window.dongclawDesktop
  if (!desktop) {
    throw new ClientApiError({
      message: '当前不是 dongclaw Windows 客户端，无法读取 U 盘授权。',
      status: 0,
      code: 'CLIENT_DESKTOP_BRIDGE_UNAVAILABLE',
    })
  }
  const status = await desktop.readPortableAuthorization()
  return {
    authorized: status.authorized,
    status: status.authorized ? 'ACTIVE' : 'UNBOUND',
    checkedAt: status.checkedAt,
  }
}

export const getStorageBreakdown = (): Promise<DeviceStorageBreakdown> =>
  window.dongclawDesktop?.readPortableStorage() ?? Promise.reject(new ClientApiError({
    message: '当前不是 dongclaw Windows 客户端，无法读取 U 盘容量。',
    status: 0,
    code: 'CLIENT_DESKTOP_BRIDGE_UNAVAILABLE',
  }))

export const getLoginDevices = (): Promise<readonly LoginDeviceRecord[]> =>
  request<readonly LoginDeviceRecord[]>(deviceEndpoints.loginDevices)
