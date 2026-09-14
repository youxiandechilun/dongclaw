package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.refund.PaymentRefundStatus;

import java.time.OffsetDateTime;

public record PaymentRefundResponse(
        String refundId,
        String refundNumber,
        String orderId,
        String amountFen,
        String pointsRecalled,
        PaymentRefundStatus status,
        String providerRefundId,
        String providerResultCode,
        OffsetDateTime requestedAt,
        OffsetDateTime completedAt,
        OffsetDateTime failedAt) {
}
