package com.dongclaw.backend.module.assistant.model.response.official;

public record OfficialAssistantSkillResponse(
        int order,
        String name,
        String description,
        String sourceSha256) {
}
