package com.dongclaw.backend.module.conversation.model.session;

import java.time.OffsetDateTime;

public record ChatSessionRecord(
        long id,
        String publicId,
        long userId,
        AssistantType assistantType,
        Long officialAssistantId,
        Long customAssistantId,
        String assistantPublicId,
        String assistantName,
        String assistantAvatarUrl,
        String assistantGreeting,
        String title,
        boolean pinned,
        OffsetDateTime lastActiveAt,
        long unfinishedTaskCount,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
