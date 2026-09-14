package com.dongclaw.backend.module.assistant.model.custom.settings;

public record CustomAssistantCreationSettingsUpdate(
        long sceneRouteId,
        long billingRuleId,
        long runtimeSceneRouteId,
        long runtimeBillingRuleId,
        int maximumTurns,
        int maximumOutputUnits,
        int requestTimeoutSeconds,
        long estimatedPoints,
        int avatarFreeRegenerations,
        long updatedBy,
        long version) {
}
