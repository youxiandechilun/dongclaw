package com.dongclaw.backend.module.assistant.model.runtime;

public record AssistantExecutionProfile(
        AssistantKind assistantKind,
        Long officialAssistantId,
        Long customAssistantId,
        long roleVersionId,
        String assistantCode,
        String assistantPublicId,
        String assistantName,
        String assistantAvatarUrl,
        String greeting,
        String roleInstruction,
        String sceneCode,
        String billingRuleKey) {

    public enum AssistantKind {
        OFFICIAL,
        CUSTOM
    }
}
