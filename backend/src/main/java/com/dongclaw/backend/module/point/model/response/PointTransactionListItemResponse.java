package com.dongclaw.backend.module.point.model.response;

import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;

import java.time.OffsetDateTime;

public record PointTransactionListItemResponse(
        String transactionId,
        String userId,
        PointTransactionType type,
        String changeAmount,
        String balanceAfter,
        String relatedObjectId,
        OffsetDateTime createdAt,
        String description,
        PointTransactionSource source,
        String administratorId) {
}
