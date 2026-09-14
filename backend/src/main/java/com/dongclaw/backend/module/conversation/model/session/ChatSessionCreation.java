package com.dongclaw.backend.module.conversation.model.session;

import java.time.OffsetDateTime;

public record ChatSessionCreation(
        String publicId,
        long userId,
        AssistantType assistantType,
        Long officialAssistantId,
        Long customAssistantId,
        String title,
        OffsetDateTime lastActiveAt) {
}
