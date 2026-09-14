/* channel 域真实接口：手机渠道绑定。 */

import type {
  ChannelBindingPoll,
  ChannelBindingQr,
  ChatChannelOverview,
  ConfirmBindingRequest,
  CreateBindingQrRequest,
  UnbindChannelRequest,
} from '../contract/channel'
import { channelEndpoints } from '../endpoints'
import { request } from '../core/http'

export const getChannelOverview = (): Promise<ChatChannelOverview> =>
  request<ChatChannelOverview>(channelEndpoints.overview)

/** 一次性短时绑定会话，二维码不含平台密钥或长期令牌。 */
export const createBindingQr = (
  body: CreateBindingQrRequest,
  idempotencyKey: string,
): Promise<ChannelBindingQr> =>
  request<ChannelBindingQr, CreateBindingQrRequest>(channelEndpoints.bindingQr, {
    method: 'POST',
    body,
    idempotencyKey,
  })

/** 绑定状态轮询，配合 subscribeLive 使用；不伪造扫码回调。 */
export const getBindingStatus = (bindingSessionId: string, signal?: AbortSignal): Promise<ChannelBindingPoll> =>
  request<ChannelBindingPoll>(channelEndpoints.bindingStatus(bindingSessionId), { signal })

/** 身份确认必须由本机用户执行，管理员不能代替确认。 */
export const confirmBinding = (body: ConfirmBindingRequest): Promise<void> =>
  request<void, ConfirmBindingRequest>(channelEndpoints.confirmBinding(body.bindingSessionId), {
    method: 'POST',
    body,
  })

export const unbindChannel = (body: UnbindChannelRequest): Promise<void> =>
  request<void, UnbindChannelRequest>(channelEndpoints.unbind(body.channelId), { method: 'POST', body })
