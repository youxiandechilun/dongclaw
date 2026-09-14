package com.dongclaw.backend.module.payment.model.response;

import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;

import java.time.OffsetDateTime;

public record ClientRechargeOrderResponse(
        String orderId,
        String orderNumber,
        String amountFen,
        String points,
        String bonusPoints,
        String channelLabel,
        RechargeOrderStatus status,
        boolean invoiceIssued,
        OffsetDateTime createdAt) {
}
