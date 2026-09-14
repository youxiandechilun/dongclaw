package com.dongclaw.backend.module.assistant.model.custom;

import java.time.OffsetDateTime;

public record AssistantWizardSessionRecord(
        long id,
        String publicId,
        long userId,
        String step,
        String status,
        String draftName,
        String draftRoleInstruction,
        String draftGreeting,
        String rolePositioning,
        String toneAndStyle,
        String defaultDeliveryFormat,
        String workflowPreference,
        long estimatedPoints,
        long settingsVersion,
        Long sceneRouteId,
        Long billingRuleId,
        Integer maximumTurns,
        Integer maximumOutputUnits,
        Integer requestTimeoutSeconds,
        String runtimeSceneCode,
        String runtimeBillingRuleKey,
        int userTurnCount,
        OffsetDateTime completedAt,
        OffsetDateTime expiresAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
