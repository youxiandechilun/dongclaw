package com.dongclaw.backend.module.conversation.model.message;

public record ChatMessagePageCriteria(
        long userId,
        String sessionPublicId,
        String beforeMessagePublicId,
        int fetchLimit) {
}
