package com.dongclaw.backend.module.assistant.model.custom.wizard;

import java.util.List;

public record AssistantWizardAiResponse(
        boolean interviewComplete,
        String nextStep,
        String message,
        List<String> suggestedReplies,
        List<ConfirmedField> confirmedFields,
        RoleDraft roleDraft) {

    public AssistantWizardAiResponse {
        suggestedReplies = suggestedReplies == null
                ? List.of() : List.copyOf(suggestedReplies);
        confirmedFields = confirmedFields == null
                ? List.of() : List.copyOf(confirmedFields);
    }

    public record ConfirmedField(String key, String label, String value) {
    }

    public record RoleDraft(
            String rolePositioning,
            List<String> capableTasks,
            List<String> excludedTasks,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference,
            String greeting,
            List<String> questionsToAsk,
            String roleInstruction,
            List<Example> examples) {

        public RoleDraft {
            capableTasks = capableTasks == null ? List.of() : List.copyOf(capableTasks);
            excludedTasks = excludedTasks == null ? List.of() : List.copyOf(excludedTasks);
            questionsToAsk = questionsToAsk == null ? List.of() : List.copyOf(questionsToAsk);
            examples = examples == null ? List.of() : List.copyOf(examples);
        }
    }

    public record Example(String userMessage, String assistantReply) {
    }
}
