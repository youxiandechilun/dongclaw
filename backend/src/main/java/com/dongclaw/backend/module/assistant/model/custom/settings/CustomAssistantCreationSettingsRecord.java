package com.dongclaw.backend.module.assistant.model.custom.settings;

import java.time.OffsetDateTime;

public record CustomAssistantCreationSettingsRecord(
        long sceneRouteId,
        String sceneRoutePublicId,
        String sceneCode,
        long billingRuleId,
        String billingRulePublicId,
        String billingRuleKey,
        long runtimeSceneRouteId,
        String runtimeSceneRoutePublicId,
        String runtimeSceneCode,
        long runtimeBillingRuleId,
        String runtimeBillingRulePublicId,
        String runtimeBillingRuleKey,
        int maximumTurns,
        int maximumOutputUnits,
        int requestTimeoutSeconds,
        long estimatedPoints,
        int avatarFreeRegenerations,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
