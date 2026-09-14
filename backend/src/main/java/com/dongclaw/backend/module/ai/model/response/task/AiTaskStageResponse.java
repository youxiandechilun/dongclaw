package com.dongclaw.backend.module.ai.model.response.task;

import java.time.OffsetDateTime;

public record AiTaskStageResponse(
        String stageId,
        int stageNumber,
        String stageCode,
        String status,
        String providerRequestId,
        String errorCode,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
