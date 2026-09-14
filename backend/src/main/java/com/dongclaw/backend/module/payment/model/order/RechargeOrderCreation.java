package com.dongclaw.backend.module.payment.model.order;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;

public record RechargeOrderCreation(
        String publicId,
        String orderNumber,
        long userId,
        long packageId,
        long paymentConfigurationId,
        long amountFen,
        long basePoints,
        long bonusPoints,
        long pointsAmount,
        PaymentChannelCode paymentChannel,
        String idempotencyKeyHash,
        RechargeOrderStatus status) {
}
