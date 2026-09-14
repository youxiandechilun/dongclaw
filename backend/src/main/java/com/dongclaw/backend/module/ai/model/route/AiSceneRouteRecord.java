package com.dongclaw.backend.module.ai.model.route;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

import java.time.OffsetDateTime;

public record AiSceneRouteRecord(
        long id,
        String publicId,
        String sceneCode,
        long routeVersion,
        AiConfigurationStatus status,
        AiSceneCapability requiredCapability,
        long primaryModelId,
        String primaryModelPublicId,
        String primaryModelName,
        Long fallbackModelId,
        String fallbackModelPublicId,
        String fallbackModelName,
        int maximumRetries,
        int taskTimeoutSeconds,
        OffsetDateTime publishedAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
