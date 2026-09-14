import type { Identifier, IsoDateTime, PollResult } from './common'

/** 登录方式由服务端配置下发，客户端不写死可用方式。 */
export type LoginMethod = 'PHONE_CODE' | 'WECHAT_QR'

export interface LoginMethodOption {
  readonly method: LoginMethod
  readonly label: string
  readonly enabled: boolean
  readonly isDefault: boolean
}

export interface LoginMethodCatalog {
  readonly options: readonly LoginMethodOption[]
  /** 后端显式开启时，打包客户端也允许显示开发者测试入口。 */
  readonly developmentLoginEnabled: boolean
}

export type VerificationPurpose = 'LOGIN' | 'BIND_PHONE' | 'CHANGE_PHONE'

export interface SendVerificationCodeRequest {
  readonly phoneNumber: string
  readonly purpose: VerificationPurpose
}

export interface SendVerificationCodeResult {
  /** 脱敏手机号，由后端生成，客户端不自行截断。 */
  readonly maskedPhoneNumber: string
  /** 重发倒计时秒数，由后端下发。 */
  readonly resendAfterSeconds: number
  readonly expiresAt: IsoDateTime
}

export interface PhoneLoginRequest {
  readonly phoneNumber: string
  readonly verificationCode: string
  /** 已勾选的协议版本，缺失时后端拒绝登录。 */
  readonly acceptedAgreementVersions: readonly string[]
}

export interface UserProfile {
  readonly userId: Identifier
  readonly nickname: string
  readonly maskedPhoneNumber: string | null
  readonly avatarUrl: string | null
  readonly status: 'ACTIVE' | 'FROZEN' | 'CLOSED'
  /** 是否仍需补充注册资料。 */
  readonly profileCompleted: boolean
  /** 是否已完成 U 盘授权绑定。 */
  readonly deviceBound: boolean
}

export interface AuthSession {
  readonly accessToken: string
  readonly refreshToken: string
  readonly expiresAt: IsoDateTime
  readonly profile: UserProfile
}

export interface WechatQrCode {
  readonly qrCodeId: Identifier
  /** 二维码图片地址或内容，由后端提供，客户端不生成。 */
  readonly qrCodeImageUrl: string
  readonly expiresAt: IsoDateTime
}

export type WechatScanState = 'WAITING_SCAN' | 'SCANNED' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED'

export interface WechatScanConfirmed {
  readonly maskedNickname: string
  readonly session: AuthSession
}

export type WechatScanPoll = PollResult<WechatScanState, WechatScanConfirmed>

export interface CompleteRegistrationRequest {
  readonly nickname: string
  /** 头像来自服务端头像库，传库内资源标识。 */
  readonly avatarResourceId: Identifier | null
}

export interface RefreshTokenRequest {
  readonly refreshToken: string
}
