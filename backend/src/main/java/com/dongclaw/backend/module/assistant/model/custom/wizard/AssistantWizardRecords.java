package com.dongclaw.backend.module.assistant.model.custom.wizard;

import java.time.OffsetDateTime;
import java.util.List;

public final class AssistantWizardRecords {

    private AssistantWizardRecords() {
    }

    public record Turn(
            long id,
            String publicId,
            String role,
            String content,
            OffsetDateTime createdAt) {
    }

    public record SuggestedReply(long turnId, String replyText) {
    }

    public record ConfirmedField(
            String key,
            String label,
            String value,
            int sortOrder) {
    }

    public record RoleItem(String itemType, int sortOrder, String itemText) {
    }

    public record RoleExample(
            String userMessage,
            String assistantReply,
            int sortOrder) {
    }

    public record ReplyClaim(
            long sessionId,
            String sessionPublicId,
            long claimedVersion,
            long sceneRouteId,
            int maximumTurns,
            int maximumOutputUnits,
            int requestTimeoutSeconds,
            int currentUserTurnCount,
            List<Turn> turns) {

        public ReplyClaim {
            turns = List.copyOf(turns);
        }
    }

    public record AiAttempt(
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

    public record UsageTotals(
            Long inputUnits,
            Long outputUnits,
            long unknownInputCount,
            long unknownOutputCount) {
    }
}
