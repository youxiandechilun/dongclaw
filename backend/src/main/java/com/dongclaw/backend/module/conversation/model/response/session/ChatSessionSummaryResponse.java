package com.dongclaw.backend.module.conversation.model.response.session;

import com.dongclaw.backend.module.conversation.model.session.AssistantType;

import java.time.OffsetDateTime;

public record ChatSessionSummaryResponse(
        String sessionId,
        String assistantId,
        AssistantType assistantKind,
        String assistantName,
        String assistantAvatarUrl,
        String title,
        OffsetDateTime lastActiveAt,
        boolean pinned,
        long unfinishedTaskCount) implements SessionListItemResponse {
}
