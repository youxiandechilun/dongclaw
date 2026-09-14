package com.dongclaw.backend.module.conversation.model.context;

import java.time.OffsetDateTime;

public record ChatSessionContextRecord(
        long sessionId,
        String summary,
        long throughMessageId,
        long estimatedUnits,
        OffsetDateTime compactedAt,
        long version) {
}
