package com.dongclaw.backend.module.ai.model.task;

public record AiTaskPointRefundClaim(
        String publicId,
        long taskId,
        long points,
        String reason,
        String idempotencyKeyHash,
        AiTaskRefundStatus status,
        String requestFingerprint,
        long requestedBy) {
}
