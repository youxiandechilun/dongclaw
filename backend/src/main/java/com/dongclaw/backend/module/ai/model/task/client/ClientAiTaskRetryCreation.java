package com.dongclaw.backend.module.ai.model.task.client;

public record ClientAiTaskRetryCreation(
        String publicId,
        long sourceTaskId,
        long userId,
        long sessionId,
        long sourceMessageId,
        Long assistantVersionId,
        Long customAssistantRoleVersionId,
        String assistantCode,
        String assistantType,
        String assistantPublicId,
        String taskType,
        String inputType,
        boolean localWorkspaceEnabled,
        long connectionVersionId,
        long modelId,
        long sceneRouteId,
        long billingRuleId,
        int attemptNumber,
        String idempotencyKeyHash,
        String requestFingerprint,
        String requestId) {
}
