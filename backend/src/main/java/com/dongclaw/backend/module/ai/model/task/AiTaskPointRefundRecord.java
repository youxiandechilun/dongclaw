package com.dongclaw.backend.module.ai.model.task;

import java.time.OffsetDateTime;

public record AiTaskPointRefundRecord(
        long id,
        String publicId,
        long taskId,
        long points,
        String reason,
        String idempotencyKeyHash,
        AiTaskRefundStatus status,
        String requestFingerprint,
        long requestedBy,
        Long pointTransactionId,
        String pointTransactionPublicId,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
