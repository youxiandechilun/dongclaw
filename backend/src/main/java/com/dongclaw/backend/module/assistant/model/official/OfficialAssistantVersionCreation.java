package com.dongclaw.backend.module.assistant.model.official;

public record OfficialAssistantVersionCreation(
        String publicId,
        long assistantId,
        long configurationVersion,
        OfficialAssistantStatus status,
        String name,
        String roleSummary,
        String roleInstruction,
        String greeting,
        String sceneCode,
        String billingRuleKey,
        String avatarUrl,
        long avatarResourceVersion,
        int sortOrder,
        long createdBy) {
}
