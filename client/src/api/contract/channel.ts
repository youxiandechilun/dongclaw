import type { Identifier, IsoDateTime, PollResult } from './common'

/** 五个平台由服务端下发，客户端不写死平台清单。 */
export interface ChatChannel {
  readonly channelId: Identifier
  readonly platformKey: string
  readonly platformLabel: string
  readonly iconUrl: string | null
  readonly bound: boolean
  /** 脱敏身份，由后端脱敏。 */
  readonly maskedIdentity: string | null
  readonly boundAt: IsoDateTime | null
  readonly available: boolean
  readonly unavailableReason: string | null
}

export interface ChatChannelOverview {
  readonly channels: readonly ChatChannel[]
  /** 手机任务要求客户端在线，状态由服务端判定。 */
  readonly clientOnline: boolean
  readonly clientOnlineNote: string
}

export interface CreateBindingQrRequest {
  readonly channelId: Identifier
}

export interface ChannelBindingQr {
  readonly bindingSessionId: Identifier
  readonly channelId: Identifier
  readonly platformLabel: string
  readonly qrCodeImageUrl: string
  readonly expiresAt: IsoDateTime
  readonly steps: readonly string[]
  readonly securityNote: string
}

/** 绑定状态，取自规范 10.8。 */
export type ChannelBindingState =
  | 'WAITING_SCAN'
  | 'SCANNED'
  | 'WAITING_CONFIRMATION'
  | 'BOUND'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'FAILED'

export interface ChannelBindingIdentity {
  readonly maskedNickname: string
  readonly maskedAccountTail: string
  readonly platformAvatarUrl: string | null
}

export type ChannelBindingPoll = PollResult<ChannelBindingState, ChannelBindingIdentity>

export interface ConfirmBindingRequest {
  readonly bindingSessionId: Identifier
  readonly confirmed: boolean
}

export interface UnbindChannelRequest {
  readonly channelId: Identifier
}
