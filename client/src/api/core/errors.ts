import type { ApiFieldError } from '../contract/common'

/** 客户端统一 API 错误。页面据此呈现真实错误态，不做任何伪造成功回退。 */
export class ClientApiError extends Error {
  readonly status: number
  readonly code: string
  readonly requestId: string | null
  readonly fieldErrors: readonly ApiFieldError[]

  constructor(options: {
    readonly message: string
    readonly status: number
    readonly code?: string
    readonly requestId?: string | null
    readonly fieldErrors?: readonly ApiFieldError[]
  }) {
    super(options.message)
    this.name = 'ClientApiError'
    this.status = options.status
    this.code = options.code ?? 'NETWORK_OR_SERVER_ERROR'
    this.requestId = options.requestId ?? null
    this.fieldErrors = options.fieldErrors ?? []
  }
}

export function apiErrorMessage(error: unknown): string {
  if (error instanceof ClientApiError) return error.message
  if (error instanceof Error) return error.message
  return '请求失败，且未返回可识别的错误信息。'
}

/** 网络层不可达，用于区分「离线或后端未启动」与「后端返回业务错误」。 */
export function isTransportFailure(error: unknown): boolean {
  return error instanceof ClientApiError && error.status === 0
}

export function isUnauthorized(error: unknown): boolean {
  return error instanceof ClientApiError && error.status === 401
}
