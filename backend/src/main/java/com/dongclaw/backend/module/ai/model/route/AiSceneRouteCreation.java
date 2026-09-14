package com.dongclaw.backend.module.ai.model.route;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

public record AiSceneRouteCreation(
        String publicId,
        String sceneCode,
        long routeVersion,
        AiConfigurationStatus status,
        AiSceneCapability requiredCapability,
        long primaryModelId,
        Long fallbackModelId,
        int maximumRetries,
        int taskTimeoutSeconds,
        long createdBy) {
}
