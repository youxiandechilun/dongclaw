package com.dongclaw.backend.module.assistant.model.custom;

import java.time.OffsetDateTime;

public final class AssistantWizardCommands {

    private AssistantWizardCommands() {
    }

    public record CreateSession(
            String publicId,
            long userId,
            long estimatedPoints,
            long settingsVersion,
            Long sceneRouteId,
            Long billingRuleId,
            Integer maximumTurns,
            Integer maximumOutputUnits,
            Integer requestTimeoutSeconds,
            String runtimeSceneCode,
            String runtimeBillingRuleKey,
            OffsetDateTime expiresAt) {

        public CreateSession(
                String publicId, long userId, long estimatedPoints,
                long settingsVersion, OffsetDateTime expiresAt) {
            this(publicId, userId, estimatedPoints, settingsVersion,
                    null, null, null, null, null, null, null, expiresAt);
        }
    }

    public record CompleteSession(
            long id,
            long version,
            String draftName,
            String draftRoleInstruction,
            String rolePositioning,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference,
            OffsetDateTime completedAt) {
    }

    public record CreateTurn(
            String publicId,
            long wizardSessionId,
            String role,
            String content) {
    }

    public record ConfirmedField(
            long wizardSessionId,
            String key,
            String label,
            String value,
            int sortOrder) {
    }

    public record RoleItem(
            long wizardSessionId,
            String itemType,
            int sortOrder,
            String itemText) {
    }

    public record RoleExample(
            long wizardSessionId,
            String userMessage,
            String assistantReply,
            int sortOrder) {
    }

    public record FinishReply(
            long id,
            long version,
            String step,
            String draftRoleInstruction,
            String draftGreeting,
            String rolePositioning,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference) {
    }

    public record AiCall(
            String publicId,
            long wizardSessionId,
            int attemptNumber,
            Long connectionVersionId,
            Long modelId,
            String providerRequestId,
            Long inputUnits,
            Long outputUnits,
            Long latencyMs,
            boolean succeeded,
            String resultCode,
            OffsetDateTime occurredAt) {
    }
}
