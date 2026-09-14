package com.dongclaw.backend.module.ai.model.task.client;

import java.time.OffsetDateTime;

public record ClientTaskStageCreation(
        String publicId,
        long taskId,
        int stageNumber,
        String stageCode,
        String status,
        OffsetDateTime startedAt) {
}
