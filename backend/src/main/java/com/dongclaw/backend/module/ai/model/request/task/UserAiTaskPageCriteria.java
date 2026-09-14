package com.dongclaw.backend.module.ai.model.request.task;

public record UserAiTaskPageCriteria(
        String userId,
        AiTaskPageQuery query) {
}
