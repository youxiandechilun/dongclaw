package com.dongclaw.backend.module.point.model.record;

import com.dongclaw.backend.module.point.model.enums.PointAdjustmentRequestStatus;

public record PointAdjustmentRequestRecord(
        long id,
        String publicId,
        String idempotencyKey,
        long userId,
        String requestFingerprint,
        PointAdjustmentRequestStatus status,
        Long transactionId,
        Long balanceBefore,
        Long accountVersionAfter) {
}
