package com.dongclaw.backend.module.payment.model.refund;

import java.time.OffsetDateTime;

public record PaymentRefundCreation(
        String publicId,
        String refundNumber,
        long orderId,
        long amountFen,
        long pointsRecalled,
        PaymentRefundStatus status,
        String reason,
        String idempotencyKeyHash,
        long requestedBy,
        OffsetDateTime requestedAt) {
}
