/*
 * 客户端统一 HTTP 封装。只有一种实现，指向真实后端，不存在 mock 分支。
 *
 * baseURL 来自运行时配置 VITE_DC_API_BASE_URL，代码中不写死域名、IP 或端口。
 * 统一注入 Bearer 令牌、Accept-Language、X-Request-Id 作为 traceId，
 * 统一处理 401 登出、网络错误、超时与幂等键。
 * 后端未实现时请求真实失败，页面呈现错误态，这是预期行为。
 */

import type { ApiEnvelope, PageQuery, PageResult } from '../contract/common'
import { BUSINESS_CODE } from '../contract/common'
import { ClientApiError } from './errors'
import { currentAccessToken, notifyUnauthorized } from './session-bridge'
import { recordClientEvent } from './client-log'

type HttpMethod = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'

/** 查询参数只接受可安全序列化的标量，禁止塞入任意对象。 */
export type QueryValue = string | number | boolean | null | undefined
export type QueryParams = Readonly<Record<string, QueryValue>>

export interface RequestOptions<Body> {
  readonly method?: HttpMethod
  readonly body?: Body
  readonly query?: QueryParams
  /** 积分下单、支付、绑定、安装等不可重复操作必须携带。 */
  readonly idempotencyKey?: string
  readonly signal?: AbortSignal
  readonly timeoutMs?: number
  /** 仅对幂等的 GET 使用；非幂等请求不自动重试，避免重复扣费。 */
  readonly retry?: number
}

const DEFAULT_TIMEOUT_MS = 20_000
const RETRY_BACKOFF_MS = 400

const apiBaseUrl = (import.meta.env.VITE_DC_API_BASE_URL ?? '').trim().replace(/\/$/, '')

/** 把服务端返回的站内资源路径转换为 Electron file:// 页面可加载的绝对地址。 */
export function resolveApiResourceUrl(path: string | null): string | null {
  if (!path || /^(?:https?:|data:|blob:)/i.test(path)) return path
  if (!apiBaseUrl) return path
  return new URL(path, `${apiBaseUrl}/`).toString()
}

export function hasApiBaseUrl(): boolean {
  return apiBaseUrl.length > 0
}

export function buildUrl(path: string, query?: QueryParams): string {
  if (!apiBaseUrl) {
    throw new ClientApiError({
      message: '缺少 VITE_DC_API_BASE_URL，无法发起真实接口请求。',
      status: 0,
      code: 'CLIENT_API_BASE_URL_MISSING',
    })
  }
  const url = new URL(`${apiBaseUrl}${path}`)
  if (query) {
    for (const [key, value] of Object.entries(query)) {
      if (value === undefined || value === null || value === '') continue
      url.searchParams.set(key, String(value))
    }
  }
  return url.toString()
}

/** 版本号在构建期注入，后端按 semver 校验 X-Client-Version。 */
export const clientVersion = __DC_CLIENT_VERSION__

export function buildHeaders(options: {
  readonly hasBody: boolean
  readonly idempotencyKey?: string
  readonly requestId: string
  readonly accept?: string
}): HeadersInit {
  const token = currentAccessToken()
  return {
    Accept: options.accept ?? 'application/json',
    'Accept-Language': 'zh-CN',
    'X-Request-Id': options.requestId,
    'X-Client-Version': clientVersion,
    ...(options.hasBody ? { 'Content-Type': 'application/json' } : {}),
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.idempotencyKey ? { 'Idempotency-Key': options.idempotencyKey } : {}),
  }
}

export function parseEnvelope<Data>(text: string, status: number): ApiEnvelope<Data> {
  if (!text) {
    throw new ClientApiError({ message: `后端返回空响应体（HTTP ${status}）。`, status: 502 })
  }
  let parsed: unknown
  try {
    parsed = JSON.parse(text)
  } catch {
    throw new ClientApiError({ message: '后端响应不是有效的 JSON。', status: 502 })
  }
  if (typeof parsed !== 'object' || parsed === null || !('code' in parsed) || !('data' in parsed)) {
    throw new ClientApiError({ message: '后端响应不符合统一响应契约。', status: 502 })
  }
  return parsed as ApiEnvelope<Data>
}

function mergeAbortSignals(timeoutMs: number, external?: AbortSignal): { signal: AbortSignal; dispose: () => void } {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(new DOMException('请求超时', 'TimeoutError')), timeoutMs)
  const forwardAbort = (): void => controller.abort(external?.reason)
  if (external) {
    if (external.aborted) forwardAbort()
    else external.addEventListener('abort', forwardAbort, { once: true })
  }
  return {
    signal: controller.signal,
    dispose: () => {
      clearTimeout(timer)
      external?.removeEventListener('abort', forwardAbort)
    },
  }
}

async function sendOnce<Data, Body>(path: string, options: RequestOptions<Body>): Promise<Data> {
  const method = options.method ?? 'GET'
  const hasBody = options.body !== undefined
  const requestId = crypto.randomUUID()
  const startedAt = performance.now()
  const { signal, dispose } = mergeAbortSignals(options.timeoutMs ?? DEFAULT_TIMEOUT_MS, options.signal)

  let response: Response
  try {
    response = await fetch(buildUrl(path, options.query), {
      method,
      credentials: 'include',
      signal,
      headers: buildHeaders({ hasBody, idempotencyKey: options.idempotencyKey, requestId }),
      body: hasBody ? JSON.stringify(options.body) : undefined,
    })
  } catch (error) {
    recordClientEvent({
      level: 'ERROR', event: 'http_request_failed', method, path, requestId,
      code: error instanceof ClientApiError ? error.code : 'CLIENT_TRANSPORT_FAILED',
      durationMs: Math.round(performance.now() - startedAt),
    })
    if (error instanceof ClientApiError) throw error
    if (error instanceof DOMException && error.name === 'TimeoutError') {
      throw new ClientApiError({ message: '请求超时，后端未在预期时间内响应。', status: 0, code: 'CLIENT_REQUEST_TIMEOUT' })
    }
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw new ClientApiError({ message: '请求已取消。', status: 0, code: 'CLIENT_REQUEST_ABORTED' })
    }
    throw new ClientApiError({
      message: error instanceof Error ? `无法连接后端：${error.message}` : '无法连接后端。',
      status: 0,
    })
  } finally {
    dispose()
  }

  let envelope: ApiEnvelope<Data>
  try {
    envelope = parseEnvelope<Data>(await response.text(), response.status)
  } catch (error) {
    recordClientEvent({
      level: 'ERROR', event: 'http_response_invalid', method, path,
      status: response.status, requestId,
      code: error instanceof ClientApiError ? error.code : 'CLIENT_RESPONSE_INVALID',
      durationMs: Math.round(performance.now() - startedAt),
    })
    throw error
  }

  if (response.status === 401) {
    notifyUnauthorized()
  }

  if (!response.ok || envelope.code !== BUSINESS_CODE.success) {
    recordClientEvent({
      level: 'WARN', event: 'http_business_rejected', method, path,
      status: response.status, requestId: envelope.requestId || requestId,
      code: envelope.code, durationMs: Math.round(performance.now() - startedAt),
    })
    throw new ClientApiError({
      message: envelope.message || `请求失败（HTTP ${response.status}）`,
      status: response.status,
      code: envelope.code,
      requestId: envelope.requestId,
      fieldErrors: envelope.errors,
    })
  }
  recordClientEvent({
    level: 'INFO', event: 'http_request_completed', method, path,
    status: response.status, requestId: envelope.requestId || requestId,
    code: envelope.code, durationMs: Math.round(performance.now() - startedAt),
  })
  return envelope.data
}

export async function request<Data, Body = never>(path: string, options: RequestOptions<Body> = {}): Promise<Data> {
  const method = options.method ?? 'GET'
  const attempts = method === 'GET' ? Math.max(0, options.retry ?? 0) + 1 : 1
  let lastError: unknown

  for (let attempt = 0; attempt < attempts; attempt += 1) {
    try {
      return await sendOnce<Data, Body>(path, options)
    } catch (error) {
      lastError = error
      const retryable =
        error instanceof ClientApiError &&
        error.status === 0 &&
        error.code !== 'CLIENT_REQUEST_ABORTED' &&
        error.code !== 'CLIENT_API_BASE_URL_MISSING'
      if (!retryable || attempt === attempts - 1) throw error
      await new Promise((resolve) => setTimeout(resolve, RETRY_BACKOFF_MS * (attempt + 1)))
    }
  }
  throw lastError
}

/** 分页 GET。总数由后端分页响应提供，不用当前页长度伪造。 */
export function getPage<Item>(path: string, query: PageQuery): Promise<PageResult<Item>> {
  return request<PageResult<Item>>(path, {
    query: {
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      keyword: query.keyword,
      sortBy: query.sortBy,
      sortDirection: query.sortDirection,
    },
  })
}

/** 文件上传使用 multipart/form-data，由浏览器自行设置边界。 */
export async function upload<Data>(
  path: string,
  form: FormData,
  options: {
    readonly signal?: AbortSignal
    readonly timeoutMs?: number
    /** 上传会产生资料记录，重试时用幂等键避免重复入库。 */
    readonly idempotencyKey?: string
  } = {},
): Promise<Data> {
  const requestId = crypto.randomUUID()
  const startedAt = performance.now()
  const { signal, dispose } = mergeAbortSignals(options.timeoutMs ?? DEFAULT_TIMEOUT_MS, options.signal)
  let response: Response
  try {
    const token = currentAccessToken()
    response = await fetch(buildUrl(path), {
      method: 'POST',
      credentials: 'include',
      signal,
      headers: {
        Accept: 'application/json',
        'Accept-Language': 'zh-CN',
        'X-Request-Id': requestId,
        'X-Client-Version': clientVersion,
        ...(options.idempotencyKey ? { 'Idempotency-Key': options.idempotencyKey } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: form,
    })
  } catch (error) {
    recordClientEvent({
      level: 'ERROR', event: 'http_upload_failed', method: 'POST', path, requestId,
      code: error instanceof ClientApiError ? error.code : 'CLIENT_UPLOAD_FAILED',
      durationMs: Math.round(performance.now() - startedAt),
    })
    if (error instanceof ClientApiError) throw error
    throw new ClientApiError({
      message: error instanceof Error ? `上传失败：${error.message}` : '上传失败。',
      status: 0,
    })
  } finally {
    dispose()
  }

  const envelope = parseEnvelope<Data>(await response.text(), response.status)
  if (response.status === 401) notifyUnauthorized()
  if (!response.ok || envelope.code !== BUSINESS_CODE.success) {
    recordClientEvent({
      level: 'WARN', event: 'http_upload_rejected', method: 'POST', path,
      status: response.status, requestId: envelope.requestId || requestId,
      code: envelope.code, durationMs: Math.round(performance.now() - startedAt),
    })
    throw new ClientApiError({
      message: envelope.message || `上传失败（HTTP ${response.status}）`,
      status: response.status,
      code: envelope.code,
      requestId: envelope.requestId,
      fieldErrors: envelope.errors,
    })
  }
  recordClientEvent({
    level: 'INFO', event: 'http_upload_completed', method: 'POST', path,
    status: response.status, requestId: envelope.requestId || requestId,
    code: envelope.code, durationMs: Math.round(performance.now() - startedAt),
  })
  return envelope.data
}
