package com.dongclaw.backend.module.conversation.model.session;

public record AssistantSearchRecord(
        String assistantId,
        AssistantType assistantKind,
        String name,
        String roleSummary,
        String avatarUrl) {
}
