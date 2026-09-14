package com.dongclaw.backend.module.ai.model.task;

public record AiTaskCreation(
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
        AiTaskStatus status,
        long reservedPoints,
        long connectionVersionId,
        long modelId,
        long sceneRouteId,
        long billingRuleId,
        String clientVersion,
        String idempotencyKeyHash,
        String requestId) {
}
