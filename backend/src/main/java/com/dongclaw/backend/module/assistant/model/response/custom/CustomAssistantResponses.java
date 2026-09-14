package com.dongclaw.backend.module.assistant.model.response.custom;

import com.dongclaw.backend.module.assistant.model.custom.RoleUpdatedBy;

import java.time.OffsetDateTime;
import java.util.List;

public final class CustomAssistantResponses {

    private CustomAssistantResponses() {
    }

    public record Summary(
            String assistantId,
            String name,
            String roleSummary,
            String avatarUrl,
            int installedSkillCount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record RoleInstruction(
            String assistantId,
            String rolePositioning,
            List<String> capableTasks,
            List<String> excludedTasks,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference,
            List<String> questionsToAsk,
            String roleInstruction,
            List<Example> examples,
            String version,
            OffsetDateTime updatedAt,
            RoleUpdatedBy lastUpdatedBy) {

        public RoleInstruction {
            capableTasks = List.copyOf(capableTasks);
            excludedTasks = List.copyOf(excludedTasks);
            questionsToAsk = List.copyOf(questionsToAsk);
            examples = List.copyOf(examples);
        }
    }

    public record Example(String exampleId, String userMessage, String assistantReply) {
    }

    public record NameCheck(boolean valid, List<NameRule> rules) {

        public NameCheck {
            rules = List.copyOf(rules);
        }
    }

    public record NameRule(
            NameRuleKey key,
            String label,
            boolean passed,
            String message) {
    }

    public enum NameRuleKey {
        DONG_PREFIX,
        LENGTH,
        NOT_OFFICIAL_DUPLICATE,
        NOT_USER_DUPLICATE,
        CONTENT_SAFE
    }
}
