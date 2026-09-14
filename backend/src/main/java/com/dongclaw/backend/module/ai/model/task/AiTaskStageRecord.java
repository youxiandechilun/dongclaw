package com.dongclaw.backend.module.ai.model.task;

import java.time.OffsetDateTime;

public record AiTaskStageRecord(
        String publicId,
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
