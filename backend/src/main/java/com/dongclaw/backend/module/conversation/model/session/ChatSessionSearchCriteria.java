package com.dongclaw.backend.module.conversation.model.session;

public record ChatSessionSearchCriteria(
        long userId,
        String keywordPattern,
        int assistantLimit,
        int sessionLimit) {
}
