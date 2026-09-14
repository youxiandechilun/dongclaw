package com.dongclaw.backend.module.conversation.model.session;

public record ChatSessionListCriteria(
        long userId,
        String assistantPublicId,
        boolean recent,
        int limit) {
}
