package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackProcessingStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;

import java.time.OffsetDateTime;

public record AdminPaymentCallbackResponse(
        String callbackId,
        PaymentChannelCode channelCode,
        String configurationId,
        String orderId,
        String providerEventId,
        String providerOrderId,
        String merchantOrderNumber,
        String eventType,
        String amountFen,
        OffsetDateTime paidAt,
        String payloadSha256,
        boolean signatureValid,
        PaymentCallbackProcessingStatus processingStatus,
        String processingCode,
        String processingMessage,
        OffsetDateTime processedAt,
        OffsetDateTime createdAt) {
}
