package com.dongclaw.backend.module.payment.model.order;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;

import java.time.OffsetDateTime;

public record RechargeOrderRecord(
        long id,
        String publicId,
        String orderNumber,
        long userId,
        String userPublicId,
        long packageId,
        String packagePublicId,
        String packageTitle,
        long paymentConfigurationId,
        String paymentConfigurationPublicId,
        String paymentChannelPublicId,
        PaymentChannelCode paymentChannel,
        String channelName,
        long amountFen,
        long basePoints,
        long bonusPoints,
        long pointsAmount,
        String channelOrderId,
        String paymentQrContent,
        OffsetDateTime paymentExpiresAt,
        RechargeOrderStatus status,
        OffsetDateTime paidAt,
        OffsetDateTime creditedAt,
        OffsetDateTime closedAt,
        String failureCode,
        boolean invoiceIssued,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
