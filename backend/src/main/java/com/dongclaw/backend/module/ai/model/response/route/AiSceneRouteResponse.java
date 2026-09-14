package com.dongclaw.backend.module.ai.model.response.route;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;

import java.time.OffsetDateTime;

public record AiSceneRouteResponse(
        String routeId,
        String sceneCode,
        String routeVersion,
        AiConfigurationStatus status,
        AiSceneCapability requiredCapability,
        String primaryModelId,
        String primaryModelName,
        String fallbackModelId,
        String fallbackModelName,
        int maximumRetries,
        int taskTimeoutSeconds,
        OffsetDateTime publishedAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
