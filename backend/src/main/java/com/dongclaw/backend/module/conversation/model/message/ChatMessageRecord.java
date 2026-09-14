package com.dongclaw.backend.module.conversation.model.message;

import java.time.OffsetDateTime;

public record ChatMessageRecord(
        long id,
        String publicId,
        long sessionId,
        String sessionPublicId,
        long userId,
        ChatMessageRole role,
        ChatMessageOrigin origin,
        String originChannelLabel,
        String content,
        String contentSha256,
        OffsetDateTime contentExpiresAt,
        OffsetDateTime contentAcknowledgedAt,
        OffsetDateTime contentClearedAt,
        Long taskId,
        String taskPublicId,
        String idempotencyKeyHash,
        String requestFingerprint,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
