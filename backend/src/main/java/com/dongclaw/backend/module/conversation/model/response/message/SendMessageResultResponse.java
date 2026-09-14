package com.dongclaw.backend.module.conversation.model.response.message;

public record SendMessageResultResponse(
        ChatMessageResponse message,
        String pendingTaskId,
        String estimatedPoints) {
}
