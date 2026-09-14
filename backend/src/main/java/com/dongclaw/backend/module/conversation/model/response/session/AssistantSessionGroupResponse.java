package com.dongclaw.backend.module.conversation.model.response.session;

import com.dongclaw.backend.module.conversation.model.session.AssistantType;

import java.util.List;

public record AssistantSessionGroupResponse(
        String assistantId,
        AssistantType assistantKind,
        List<ChatSessionSummaryResponse> sessions) implements SessionListItemResponse {

    public AssistantSessionGroupResponse {
        sessions = List.copyOf(sessions);
    }
}
