package com.dongclaw.backend.module.assistant.model.response.official;

import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;

import java.time.OffsetDateTime;
import java.util.List;

public record OfficialAssistantResponse(
        String assistantId,
        String configurationId,
        String code,
        String configurationVersion,
        OfficialAssistantStatus status,
        String name,
        String roleSummary,
        String roleInstruction,
        String greeting,
        String sceneCode,
        String billingRuleKey,
        String billingRuleName,
        String avatarUrl,
        String avatarResourceVersion,
        int sortOrder,
        int builtInSkillCount,
        List<OfficialAssistantSkillResponse> builtInSkills,
        String version,
        OffsetDateTime publishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public OfficialAssistantResponse {
        builtInSkills = List.copyOf(builtInSkills);
    }
}
