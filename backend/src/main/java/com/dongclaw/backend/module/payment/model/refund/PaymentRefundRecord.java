package com.dongclaw.backend.module.payment.model.refund;

import java.time.OffsetDateTime;

public record PaymentRefundRecord(
        long id,
        String publicId,
        String refundNumber,
        long orderId,
        String providerRefundId,
        long amountFen,
        long pointsRecalled,
        PaymentRefundStatus status,
        String reason,
        String idempotencyKeyHash,
        long requestedBy,
        String providerResultCode,
        OffsetDateTime requestedAt,
        OffsetDateTime completedAt,
        OffsetDateTime failedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
