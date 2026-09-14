package com.dongclaw.backend.module.assistant.model.official.skill;

public record OfficialAssistantSkillRecord(
        int skillOrder,
        String name,
        String description,
        String instruction,
        String sourceSha256) {
}
