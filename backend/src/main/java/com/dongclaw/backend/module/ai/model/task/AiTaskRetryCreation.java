package com.dongclaw.backend.module.ai.model.task;

public record AiTaskRetryCreation(
        String publicId,
        long userId,
        long deviceId,
        Long assistantVersionId,
        Long customAssistantRoleVersionId,
        String assistantCode,
        String assistantType,
        String assistantPublicId,
        String taskType,
        String inputType,
        Long connectionVersionId,
        Long modelId,
        Long sceneRouteId,
        Long billingRuleId,
        long retryOfTaskId,
        int attemptNumber,
        String clientVersion,
        String idempotencyKeyHash,
        String requestId) {
}
