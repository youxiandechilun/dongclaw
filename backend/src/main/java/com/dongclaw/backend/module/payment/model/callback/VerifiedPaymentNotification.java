package com.dongclaw.backend.module.payment.model.callback;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;

import java.time.OffsetDateTime;

public record VerifiedPaymentNotification(
        long channelId,
        long configurationId,
        PaymentChannelCode channelCode,
        String providerEventId,
        String providerOrderId,
        String merchantOrderNumber,
        String eventType,
        long amountFen,
        OffsetDateTime paidAt,
        String payloadSha256) {
}
