import type { ApiEnvelope } from '../contract/common'
import { BUSINESS_CODE } from '../contract/common'
import { ClientApiError } from './errors'
import { buildHeaders, buildUrl, parseEnvelope } from './http'
import { notifyUnauthorized } from './session-bridge'
import { recordClientEvent } from './client-log'

export interface ServerEvent {
  readonly id: string | null
  readonly event: string | null
  readonly data: string
}

export interface ServerEventSubscription {
  readonly stop: () => void
}

export interface ServerEventHandlers {
  readonly onEvent: (event: ServerEvent) => void
  readonly onError: (error: ClientApiError) => void
  readonly onClosed?: () => void
}

function parseBlock(block: string): ServerEvent | null {
  let id: string | null = null
  let event: string | null = null
  const data: string[] = []
  for (const line of block.split('\n')) {
    if (line.startsWith(':')) continue
    const separator = line.indexOf(':')
    const field = separator < 0 ? line : line.slice(0, separator)
    const rawValue = separator < 0 ? '' : line.slice(separator + 1)
    const value = rawValue.startsWith(' ') ? rawValue.slice(1) : rawValue
    if (field === 'id') id = value
    if (field === 'event') event = value
    if (field === 'data') data.push(value)
  }
  return data.length === 0 ? null : { id, event, data: data.join('\n') }
}

function normalizeTransportError(error: unknown): ClientApiError {
  if (error instanceof ClientApiError) return error
  if (error instanceof DOMException && error.name === 'AbortError') {
    return new ClientApiError({
      message: '事件流已取消。', status: 0, code: 'CLIENT_REQUEST_ABORTED',
    })
  }
  return new ClientApiError({
    message: error instanceof Error ? `实时连接失败：${error.message}` : '实时连接失败。',
    status: 0,
    code: 'CLIENT_EVENT_STREAM_FAILED',
  })
}

async function rejectedResponse(response: Response): Promise<ClientApiError> {
  const text = await response.text()
  try {
    const envelope: ApiEnvelope<unknown> = parseEnvelope<unknown>(text, response.status)
    return new ClientApiError({
      message: envelope.message || `实时连接失败（HTTP ${response.status}）`,
      status: response.status,
      code: envelope.code,
      requestId: envelope.requestId,
      fieldErrors: envelope.errors,
    })
  } catch {
    return new ClientApiError({
      message: `实时连接失败（HTTP ${response.status}）`,
      status: response.status,
      code: 'CLIENT_EVENT_STREAM_REJECTED',
    })
  }
}

export function subscribeServerEvents(
  path: string,
  handlers: ServerEventHandlers,
): ServerEventSubscription {
  const controller = new AbortController()
  let stopped = false

  const run = async (): Promise<void> => {
    const requestId = crypto.randomUUID()
    try {
      const response = await fetch(buildUrl(path), {
        method: 'GET',
        credentials: 'include',
        signal: controller.signal,
        headers: buildHeaders({
          hasBody: false, requestId, accept: 'text/event-stream',
        }),
      })
      if (response.status === 401) notifyUnauthorized()
      if (!response.ok) throw await rejectedResponse(response)
      if (!response.body) {
        throw new ClientApiError({
          message: '后端未返回可读取的实时数据流。',
          status: 502,
          code: 'CLIENT_EVENT_STREAM_EMPTY',
        })
      }
      recordClientEvent({ level: 'INFO', event: 'event_stream_connected', path, requestId })
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      while (!stopped) {
        const result = await reader.read()
        buffer = (buffer + decoder.decode(result.value, { stream: !result.done }))
          .replace(/\r\n/g, '\n')
        let boundary = buffer.indexOf('\n\n')
        while (boundary >= 0) {
          const parsed = parseBlock(buffer.slice(0, boundary))
          buffer = buffer.slice(boundary + 2)
          if (parsed) handlers.onEvent(parsed)
          boundary = buffer.indexOf('\n\n')
        }
        if (result.done) break
      }
      if (!stopped) handlers.onClosed?.()
    } catch (error) {
      const normalized = normalizeTransportError(error)
      if (stopped || normalized.code === 'CLIENT_REQUEST_ABORTED') return
      recordClientEvent({
        level: 'WARN', event: 'event_stream_failed', path, requestId,
        status: normalized.status, code: normalized.code,
      })
      handlers.onError(normalized)
    }
  }

  void run()
  return {
    stop: () => {
      if (stopped) return
      stopped = true
      controller.abort()
    },
  }
}
