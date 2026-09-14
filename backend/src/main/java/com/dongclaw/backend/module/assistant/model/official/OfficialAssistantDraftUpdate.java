package com.dongclaw.backend.module.assistant.model.official;

public record OfficialAssistantDraftUpdate(
        long id,
        String name,
        String roleSummary,
        String roleInstruction,
        String greeting,
        String sceneCode,
        String billingRuleKey,
        String avatarUrl,
        long avatarResourceVersion,
        int sortOrder,
        long version) {
}
