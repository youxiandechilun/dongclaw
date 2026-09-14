package com.dongclaw.backend.module.payment.model.callback;

import java.time.OffsetDateTime;

public record PaymentCallbackRecord(
        long id,
        String publicId,
        long channelId,
        long configurationId,
        Long orderId,
        String providerEventId,
        String providerOrderId,
        String merchantOrderNumber,
        String eventType,
        Long amountFen,
        OffsetDateTime paidAt,
        String payloadSha256,
        boolean signatureValid,
        PaymentCallbackProcessingStatus processingStatus,
        String processingCode,
        String processingMessage,
        OffsetDateTime processedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
