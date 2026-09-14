package com.dongclaw.backend.module.point.model.record;

import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;

import java.time.OffsetDateTime;

public record PointTransactionRecord(
        long id,
        String publicId,
        long accountId,
        String userPublicId,
        PointTransactionType transactionType,
        long pointsDelta,
        long balanceAfter,
        String businessReference,
        String description,
        PointTransactionSource source,
        String administratorPublicId,
        String idempotencyKey,
        String requestFingerprint,
        OffsetDateTime createdAt) {
}
