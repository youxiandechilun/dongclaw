package com.dongclaw.backend.module.point.model.record;

import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;

public record PointTransactionCreation(
        String publicId,
        long accountId,
        PointTransactionType transactionType,
        long pointsDelta,
        long balanceAfter,
        String businessReference,
        String description,
        PointTransactionSource source,
        Long administratorId,
        String idempotencyKey,
        String requestFingerprint,
        String requestId) {
}
