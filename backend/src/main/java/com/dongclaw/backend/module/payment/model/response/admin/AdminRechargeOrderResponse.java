package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;

import java.time.OffsetDateTime;

public record AdminRechargeOrderResponse(
        String orderId,
        String userId,
        String amount,
        String basePoints,
        String giftPoints,
        PaymentChannelCode paymentChannel,
        String channelOrderId,
        RechargeOrderStatus paymentStatus,
        String creditStatus,
        OffsetDateTime createdAt,
        OffsetDateTime paidAt,
        String latestRefundId,
        String refundStatus) {
}
