package com.dongclaw.backend.module.ai.model.response.task;

import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;

import java.time.OffsetDateTime;

public record AiTaskResponse(
        String taskId,
        String userId,
        String deviceId,
        String assistantCode,
        String assistantType,
        String assistantId,
        String taskType,
        String inputType,
        AiTaskStatus status,
        String connectionConfigurationId,
        String modelId,
        String modelName,
        String sceneRouteId,
        String billingRuleId,
        String retryOfTaskId,
        int attemptNumber,
        String reservedPoints,
        String settledPoints,
        String refundedPoints,
        String providerTaskId,
        boolean resultDownloaded,
        OffsetDateTime resultExpiresAt,
        String clientVersion,
        String requestId,
        String errorCode,
        String errorMessage,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        OffsetDateTime updatedAt) {
}
