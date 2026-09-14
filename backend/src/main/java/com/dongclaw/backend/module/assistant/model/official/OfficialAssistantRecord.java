package com.dongclaw.backend.module.assistant.model.official;

import java.time.OffsetDateTime;

public record OfficialAssistantRecord(
        long id,
        String configurationPublicId,
        long assistantId,
        String assistantPublicId,
        String assistantCode,
        long configurationVersion,
        OfficialAssistantStatus status,
        String name,
        String roleSummary,
        String roleInstruction,
        String greeting,
        String sceneCode,
        String billingRuleKey,
        String billingRuleName,
        String avatarUrl,
        long avatarResourceVersion,
        int sortOrder,
        int builtInSkillCount,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
