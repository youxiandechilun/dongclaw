import type { Identifier, IsoDateTime, LongInteger } from './common'

/** U 盘授权绑定状态，与规范 10.x 的设备绑定业务码对应。 */
export type DeviceBindingStatus = 'UNBOUND' | 'ACTIVE' | 'FROZEN' | 'CONFLICT'

export interface DeviceDescriptor {
  /** 脱敏硬件序列，由后端脱敏。 */
  readonly maskedSerialNumber: string
  /** 容量只能由客户端本地文件服务读取；云端授权接口固定返回 null。 */
  readonly capacityBytes: LongInteger | null
  /** 剩余空间只能由客户端本地文件服务读取；云端授权接口固定返回 null。 */
  readonly freeBytes: LongInteger | null
  readonly verified: boolean
}

export interface DeviceBinding {
  readonly bindingId: Identifier
  readonly status: DeviceBindingStatus
  readonly device: DeviceDescriptor
  readonly boundAt: IsoDateTime | null
  readonly lastActiveAt: IsoDateTime | null
}

export interface DeviceBindingConflict {
  readonly currentDevice: DeviceDescriptor
  readonly boundDevice: DeviceDescriptor
  readonly boundDeviceLastActiveAt: IsoDateTime | null
}

export interface BindDeviceRequest {
  /** 由客户端主进程读取的硬件标识，服务端签发授权凭证。密钥不落客户端。 */
  readonly deviceFingerprint: string
  /** 冲突时用户确认冻结旧授权后再次提交。 */
  readonly freezeExistingBinding: boolean
}

export interface UnbindDeviceRequest {
  readonly bindingId: Identifier
  readonly reason: string
}

export interface DeviceAuthorizationCheck {
  readonly authorized: boolean
  readonly status: DeviceBindingStatus
  readonly checkedAt: IsoDateTime
}

export interface DeviceStorageBreakdown {
  readonly totalBytes: LongInteger
  readonly freeBytes: LongInteger
  readonly sessionBytes: LongInteger
  readonly materialBytes: LongInteger
  readonly resultBytes: LongInteger
  readonly temporaryBytes: LongInteger
  readonly skillPackageBytes: LongInteger
}

export interface LoginDeviceRecord {
  readonly bindingId: Identifier
  readonly maskedSerialNumber: string
  readonly lastActiveAt: IsoDateTime
  readonly current: boolean
}
