package com.dongclaw.backend.module.conversation.model.response.session;

import com.dongclaw.backend.module.conversation.model.session.AssistantType;

import java.util.List;

public record SessionSearchResponse(
        List<Assistant> assistants,
        List<ChatSessionSummaryResponse> sessions) {

    public SessionSearchResponse {
        assistants = List.copyOf(assistants);
        sessions = List.copyOf(sessions);
    }

    public record Assistant(
            String assistantId,
            AssistantType assistantKind,
            String name,
            String roleSummary,
            String avatarUrl) {
    }
}
