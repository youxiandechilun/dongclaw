package com.dongclaw.backend.module.assistant.model.response.custom;

import java.time.OffsetDateTime;
import java.util.List;

public record AssistantWizardResponse(
        String wizardSessionId,
        String step,
        List<Turn> turns,
        List<ConfirmedField> confirmedFields,
        String draftName,
        String draftRoleInstruction,
        String estimatedPoints) {

    public AssistantWizardResponse {
        turns = List.copyOf(turns);
        confirmedFields = List.copyOf(confirmedFields);
    }

    public record Turn(
            String turnId,
            String role,
            String content,
            OffsetDateTime createdAt,
            List<String> suggestedReplies) {

        public Turn {
            suggestedReplies = List.copyOf(suggestedReplies);
        }
    }

    public record ConfirmedField(String key, String label, String value) {
    }
}
