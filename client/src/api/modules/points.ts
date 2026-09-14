/* points 域真实接口，用户侧货币统一叫「积分」。 */

import type { PageResult } from '../contract/common'
import type {
  CreateRechargeOrderRequest,
  InvoiceRecord,
  InvoiceRequestPayload,
  PaymentIntent,
  PaymentStatusPoll,
  PointsBalance,
  PointsFlowQuery,
  PointsFlowRecord,
  PointsOverview,
  RechargeCatalog,
  RechargeOrder,
} from '../contract/points'
import { pointsEndpoints } from '../endpoints'
import { request } from '../core/http'

export const getPointsOverview = (): Promise<PointsOverview> =>
  request<PointsOverview>(pointsEndpoints.overview)

export const getPointsBalance = (): Promise<PointsBalance> => request<PointsBalance>(pointsEndpoints.balance)

/** 套餐与支付渠道由服务端配置下发。 */
export const getRechargeCatalog = (): Promise<RechargeCatalog> =>
  request<RechargeCatalog>(pointsEndpoints.rechargeCatalog)

export const createRechargeOrder = (
  body: CreateRechargeOrderRequest,
  idempotencyKey: string,
): Promise<RechargeOrder> =>
  request<RechargeOrder, CreateRechargeOrderRequest>(pointsEndpoints.createOrder, {
    method: 'POST',
    body,
    idempotencyKey,
  })

/** 支付二维码由服务端生成，客户端不构造支付串。 */
export const getPaymentIntent = (orderId: string): Promise<PaymentIntent> =>
  request<PaymentIntent>(pointsEndpoints.orderPaymentIntent(orderId), { method: 'POST' })

/** 支付结果轮询，配合 subscribeLive 使用；不伪造支付回调。 */
export const getPaymentStatus = (orderId: string, signal?: AbortSignal): Promise<PaymentStatusPoll> =>
  request<PaymentStatusPoll>(pointsEndpoints.orderStatus(orderId), { signal })

export const closeOrder = (orderId: string): Promise<RechargeOrder> =>
  request<RechargeOrder>(pointsEndpoints.closeOrder(orderId), { method: 'POST' })

export const getPointsFlows = (query: PointsFlowQuery): Promise<PageResult<PointsFlowRecord>> =>
  request<PageResult<PointsFlowRecord>>(pointsEndpoints.flows, {
    query: {
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      type: query.type,
      createdFrom: query.createdFrom,
      createdTo: query.createdTo,
    },
  })

export const getRechargeOrders = (pageNo: number, pageSize: number): Promise<PageResult<RechargeOrder>> =>
  request<PageResult<RechargeOrder>>(pointsEndpoints.orders, { query: { pageNo, pageSize } })

export const requestInvoice = (body: InvoiceRequestPayload, idempotencyKey: string): Promise<InvoiceRecord> =>
  request<InvoiceRecord, InvoiceRequestPayload>(pointsEndpoints.invoiceRequests, {
    method: 'POST',
    body,
    idempotencyKey,
  })
