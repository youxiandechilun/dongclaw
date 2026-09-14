/*
 * 等待类流程（任务状态、扫码结果、支付结果、渠道绑定）的统一订阅抽象。
 *
 * 首版以后端返回的 nextPollAfterMs 驱动轮询；产品第 11.4 节要求客户端通过
 * 授权的 WSS 出站连接接收手机任务，因此这里把订阅抽象成与传输无关的形态，
 * 后续把 pollOnce 换成 WSS 推送即可，调用方不改。
 *
 * 这里不产生任何业务数据：没有后端响应时不推送状态，也不编造进度。
 */

import type { PollResult } from '../contract/common'
import { ClientApiError } from './errors'

export type LiveChannelPhase = 'idle' | 'watching' | 'settled' | 'failed'

export interface LiveSubscription {
  readonly stop: () => void
}

export interface LiveChannelHandlers<State extends string, Payload> {
  /** 每次真实响应后回调，state 由后端给出。 */
  readonly onUpdate: (result: PollResult<State, Payload>) => void
  /** 请求失败时回调，页面据此显示真实错误，不静默重试成功。 */
  readonly onError: (error: ClientApiError) => void
  /** 到达终态后回调一次，用于刷新余额、列表等受任务影响的真实数据。 */
  readonly onComplete?: (result: PollResult<State, Payload>) => void
}

export interface LiveChannelOptions<State extends string, Payload> extends LiveChannelHandlers<State, Payload> {
  /** 真实的单次状态查询请求。 */
  readonly pollOnce: (signal: AbortSignal) => Promise<PollResult<State, Payload>>
  /** 判定终态；返回 true 时停止订阅。 */
  readonly isTerminal: (state: State) => boolean
  /** 后端未提供 nextPollAfterMs 时的兜底间隔，仅为技术常量。 */
  readonly fallbackIntervalMs?: number
}

const FALLBACK_INTERVAL_MS = 2_000
const TRANSIENT_RETRY_LIMIT = 4
const TRANSIENT_RETRY_BASE_MS = 500

/**
 * 启动一次等待订阅。
 *
 * 当前由真实状态接口驱动；服务端提供 WSS 推送后可替换内部传输，
 * 保留本函数签名与 LiveSubscription 返回值。
 */
export function subscribeLive<State extends string, Payload>(
  options: LiveChannelOptions<State, Payload>,
): LiveSubscription {
  const controller = new AbortController()
  let timer: ReturnType<typeof setTimeout> | null = null
  let stopped = false
  let transientFailures = 0

  const stop = (): void => {
    if (stopped) return
    stopped = true
    if (timer !== null) clearTimeout(timer)
    controller.abort()
  }

  const tick = async (): Promise<void> => {
    if (stopped) return
    try {
      const result = await options.pollOnce(controller.signal)
      if (stopped) return
      transientFailures = 0
      options.onUpdate(result)
      if (options.isTerminal(result.state)) {
        stop()
        options.onComplete?.(result)
        return
      }
      const wait = result.nextPollAfterMs ?? options.fallbackIntervalMs ?? FALLBACK_INTERVAL_MS
      timer = setTimeout(() => void tick(), wait)
    } catch (error) {
      if (stopped) return
      const normalized = error instanceof ClientApiError
        ? error
        : new ClientApiError({ message: '状态查询失败。', status: 0 })
      const transient = normalized.status === 0 && normalized.code !== 'CLIENT_REQUEST_ABORTED'
      if (transient && transientFailures < TRANSIENT_RETRY_LIMIT) {
        transientFailures += 1
        timer = setTimeout(
          () => void tick(),
          TRANSIENT_RETRY_BASE_MS * transientFailures,
        )
        return
      }
      stop()
      options.onError(normalized)
    }
  }

  void tick()
  return { stop }
}
