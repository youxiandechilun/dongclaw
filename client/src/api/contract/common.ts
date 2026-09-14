/*
 * 客户端临时契约来源。后端生成 OpenAPI 后由 client/src/api/generated/ 替换，
 * 并逐模块删除这里的手写类型；手写期间不得与 generated 存在同名类型。
 * 类型规则照《管理员前端接口与开发规范》第 5、6、7 章。
 */

/** 长整数与 ID 在 JSON 中一律为十进制字符串，禁止 Number 转换。 */
export type Identifier = string
export type LongInteger = string
/** 人民币金额整数分。 */
export type MoneyFen = string
/** 积分，十进制字符串，可为负。 */
export type PointAmount = string
/** ISO 8601，带时区偏移。 */
export type IsoDateTime = string
/** YYYY-MM-DD。 */
export type IsoDate = string
/** 比率，十进制字符串。 */
export type DecimalRate = string

export interface ApiFieldError {
  readonly field: string
  readonly code: string
  readonly message: string
}

export interface ApiEnvelope<Data> {
  readonly code: string
  readonly message: string
  readonly data: Data
  readonly errors: readonly ApiFieldError[]
  readonly requestId: string
  readonly timestamp: IsoDateTime
}

export interface PageQuery {
  readonly pageNo: number
  readonly pageSize: number
  readonly keyword?: string
  readonly sortBy?: string
  readonly sortDirection?: SortDirection
}

export type SortDirection = 'ASC' | 'DESC'

export interface PageResult<Item> {
  readonly items: readonly Item[]
  readonly pageNo: number
  readonly pageSize: number
  readonly total: LongInteger
  readonly totalPages: number
}

export const DEFAULT_PAGE_SIZE = 20
export const MAX_PAGE_SIZE = 100

/** 通用与认证业务码，取自规范 9.1。 */
export const BUSINESS_CODE = {
  success: 'COMMON_SUCCESS',
  validationFailed: 'COMMON_VALIDATION_FAILED',
  resourceNotFound: 'COMMON_RESOURCE_NOT_FOUND',
  versionConflict: 'COMMON_VERSION_CONFLICT',
  idempotencyConflict: 'COMMON_IDEMPOTENCY_CONFLICT',
  authRequired: 'AUTH_REQUIRED',
  authInvalidCredentials: 'AUTH_INVALID_CREDENTIALS',
  authTokenExpired: 'AUTH_TOKEN_EXPIRED',
  authForbidden: 'AUTH_FORBIDDEN',
  pointsInsufficient: 'POINTS_INSUFFICIENT',
  taskResultExpired: 'TASK_RESULT_EXPIRED',
  deviceAlreadyBoundToOtherUser: 'DEVICE_ALREADY_BOUND_TO_OTHER_USER',
  deviceNotRegistered: 'DEVICE_NOT_REGISTERED',
  skillTargetInvalid: 'SKILL_TARGET_INVALID',
  chatBindingQrExpired: 'CHAT_BINDING_QR_EXPIRED',
  chatBindingConfirmationRequired: 'CHAT_BINDING_CONFIRMATION_REQUIRED',
  chatClientOffline: 'CHAT_CLIENT_OFFLINE',
} as const

export type BusinessCode = (typeof BUSINESS_CODE)[keyof typeof BUSINESS_CODE]

export interface VersionedRequest {
  readonly version: string
}

/** 长轮询与推送接口的统一形态，便于后续替换为 WSS，不改调用方。 */
export interface PollResult<State extends string, Payload> {
  readonly state: State
  readonly payload: Payload | null
  /** 后端建议的下次轮询间隔毫秒；由后端决定，前端不自行编造。 */
  readonly nextPollAfterMs: number | null
}
