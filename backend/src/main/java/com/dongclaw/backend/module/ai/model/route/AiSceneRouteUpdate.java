package com.dongclaw.backend.module.ai.model.route;

public record AiSceneRouteUpdate(
        long id,
        AiSceneCapability requiredCapability,
        long primaryModelId,
        Long fallbackModelId,
        int maximumRetries,
        int taskTimeoutSeconds,
        long version) {
}
