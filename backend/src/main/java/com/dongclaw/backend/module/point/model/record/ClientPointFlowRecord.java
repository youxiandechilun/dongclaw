package com.dongclaw.backend.module.point.model.record;

import com.dongclaw.backend.module.point.model.enums.PointTransactionType;

import java.time.OffsetDateTime;

public record ClientPointFlowRecord(
        String publicId,
        PointTransactionType transactionType,
        long pointsDelta,
        long balanceAfter,
        String businessReference,
        String description,
        String orderNumber,
        OffsetDateTime createdAt) {
}
