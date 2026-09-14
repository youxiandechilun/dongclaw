package com.dongclaw.backend.module.assistant.model.official.skill;

public record OfficialAssistantSkillDocument(
        String name,
        String description,
        String instruction,
        String sourceSha256) {
}
