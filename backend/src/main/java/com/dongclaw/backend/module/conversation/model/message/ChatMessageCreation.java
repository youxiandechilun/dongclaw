package com.dongclaw.backend.module.conversation.model.message;

public record ChatMessageCreation(
        String publicId,
        long sessionId,
        ChatMessageRole role,
        ChatMessageOrigin origin,
        String originChannelLabel,
        String content,
        String contentSha256,
        java.time.OffsetDateTime contentExpiresAt,
        Long taskId,
        String idempotencyKeyHash,
        String requestFingerprint) {
}
