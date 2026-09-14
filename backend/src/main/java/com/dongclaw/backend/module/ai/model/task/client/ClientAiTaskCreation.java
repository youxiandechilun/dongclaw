package com.dongclaw.backend.module.ai.model.task.client;

public record ClientAiTaskCreation(
        String publicId,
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
        String idempotencyKeyHash,
        String requestFingerprint,
        String requestId) {
}
