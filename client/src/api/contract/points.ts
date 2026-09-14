import type { Identifier, IsoDateTime, MoneyFen, PointAmount, PollResult } from './common'

export interface PointsBalance {
  readonly availablePoints: PointAmount
  readonly rechargedPoints: PointAmount
  readonly grantedPoints: PointAmount
  readonly consumedPoints: PointAmount
}

export interface PointsOverview {
  readonly balance: PointsBalance
  readonly monthlyConsumedPoints: PointAmount
  readonly monthlyTaskCount: string
  readonly averagePointsPerTask: PointAmount
}

export type PointsFlowType = 'RECHARGE' | 'CONSUME' | 'GRANT' | 'RELEASE' | 'REFUND'

export interface PointsFlowRecord {
  readonly flowId: Identifier
  readonly type: PointsFlowType
  readonly description: string
  readonly changedPoints: PointAmount
  readonly balanceAfter: PointAmount
  readonly orderNumber: string | null
  readonly assistantName: string | null
  readonly assistantAvatarUrl: string | null
  readonly createdAt: IsoDateTime
}

export interface PointsFlowQuery {
  readonly pageNo: number
  readonly pageSize: number
  readonly type?: PointsFlowType
  readonly createdFrom?: IsoDateTime
  readonly createdTo?: IsoDateTime
}

/** 充值套餐由服务端配置，客户端不写死套餐与价格。 */
export interface RechargePackage {
  readonly packageId: Identifier
  readonly title: string
  readonly points: PointAmount
  readonly bonusPoints: PointAmount
  readonly priceFen: MoneyFen
  readonly recommended: boolean
}

export interface PaymentChannelOption {
  readonly channelId: Identifier
  readonly label: string
  readonly available: boolean
  readonly unavailableReason: string | null
}

export interface RechargeCatalog {
  readonly packages: readonly RechargePackage[]
  readonly channels: readonly PaymentChannelOption[]
  readonly refundPolicyUrl: string | null
}

export interface CreateRechargeOrderRequest {
  readonly packageId: Identifier
  readonly channelId: Identifier
}

/** 充值订单状态，取自规范 10.2。 */
export type RechargeOrderStatus =
  | 'PENDING'
  | 'PAYING'
  | 'PAID'
  | 'CREDITED'
  | 'PAYMENT_FAILED'
  | 'CLOSED'
  | 'REFUNDING'
  | 'REFUNDED'
  | 'CALLBACK_ERROR'

export interface RechargeOrder {
  readonly orderId: Identifier
  readonly orderNumber: string
  readonly amountFen: MoneyFen
  readonly points: PointAmount
  readonly bonusPoints: PointAmount
  readonly channelLabel: string
  readonly status: RechargeOrderStatus
  readonly invoiceIssued: boolean
  readonly createdAt: IsoDateTime
}

export interface PaymentIntent {
  readonly orderId: Identifier
  readonly orderNumber: string
  readonly channelLabel: string
  readonly amountFen: MoneyFen
  /** 支付二维码由服务端生成，客户端不构造支付串。 */
  readonly qrCodeImageUrl: string
  readonly expiresAt: IsoDateTime
}

export interface PaymentSettlement {
  readonly order: RechargeOrder
  readonly creditedPoints: PointAmount
  readonly balanceAfter: PointAmount
  readonly failureReason: string | null
}

export type PaymentStatusPoll = PollResult<RechargeOrderStatus, PaymentSettlement>

export type InvoiceType = 'PERSONAL' | 'ENTERPRISE'

export interface InvoiceRequestPayload {
  readonly orderId: Identifier
  readonly invoiceType: InvoiceType
  readonly title: string
  readonly taxNumber: string | null
  readonly email: string
}

export interface InvoiceRecord {
  readonly invoiceRequestId: Identifier
  readonly orderNumber: string
  readonly status: 'PENDING' | 'ISSUED' | 'REVERSED' | 'REJECTED'
  readonly invoiceNumber: string | null
  readonly issuedAt: IsoDateTime | null
}
