package com.dongclaw.backend.module.assistant.model.response.custom;

import java.time.OffsetDateTime;

public record CustomAssistantCreationSettingsResponse(
        String sceneRouteId,
        String sceneCode,
        String billingRuleId,
        String billingRuleKey,
        String runtimeSceneRouteId,
        String runtimeSceneCode,
        String runtimeBillingRuleId,
        String runtimeBillingRuleKey,
        int maximumTurns,
        int maximumOutputUnits,
        int requestTimeoutSeconds,
        String estimatedPoints,
        int avatarFreeRegenerations,
        String version,
        OffsetDateTime updatedAt) {
}
