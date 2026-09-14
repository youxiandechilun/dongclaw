package com.dongclaw.backend.module.conversation.model.response.session;

public sealed interface SessionListItemResponse
        permits ChatSessionSummaryResponse, AssistantSessionGroupResponse {
}
