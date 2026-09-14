import { afterEach, describe, expect, it, vi } from 'vitest'
import type { PollResult } from '../contract/common'
import { ClientApiError } from './errors'
import { subscribeLive } from './live-channel'

interface TestPayload {
  readonly revision: number
}

function result(state: 'RUNNING' | 'SETTLED'): PollResult<'RUNNING' | 'SETTLED', TestPayload> {
  return {
    state,
    payload: { revision: state === 'RUNNING' ? 1 : 2 },
    nextPollAfterMs: state === 'RUNNING' ? 100 : null,
  }
}

afterEach(() => {
  vi.useRealTimers()
})

describe('实时状态订阅', () => {
  it('启动后立即查询，并持续到服务端终态', async () => {
    vi.useFakeTimers()
    const pollOnce = vi.fn()
      .mockResolvedValueOnce(result('RUNNING'))
      .mockResolvedValueOnce(result('SETTLED'))
    const onUpdate = vi.fn()
    const onComplete = vi.fn()

    subscribeLive({
      pollOnce,
      isTerminal: (state) => state === 'SETTLED',
      onUpdate,
      onComplete,
      onError: vi.fn(),
    })

    await vi.runAllTimersAsync()
    expect(pollOnce).toHaveBeenCalledTimes(2)
    expect(onUpdate).toHaveBeenCalledTimes(2)
    expect(onComplete).toHaveBeenCalledOnce()
  })

  it('短暂断网会重试，不会立即停止任务观察', async () => {
    vi.useFakeTimers()
    const transportError = new ClientApiError({
      message: '网络暂时不可用', status: 0, code: 'NETWORK_OR_SERVER_ERROR',
    })
    const pollOnce = vi.fn()
      .mockRejectedValueOnce(transportError)
      .mockRejectedValueOnce(transportError)
      .mockResolvedValueOnce(result('SETTLED'))
    const onError = vi.fn()

    subscribeLive({
      pollOnce,
      isTerminal: (state) => state === 'SETTLED',
      onUpdate: vi.fn(),
      onComplete: vi.fn(),
      onError,
    })

    await vi.runAllTimersAsync()
    expect(pollOnce).toHaveBeenCalledTimes(3)
    expect(onError).not.toHaveBeenCalled()
  })
})
