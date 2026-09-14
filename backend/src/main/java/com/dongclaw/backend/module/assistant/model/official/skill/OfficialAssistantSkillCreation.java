package com.dongclaw.backend.module.assistant.model.official.skill;

public record OfficialAssistantSkillCreation(
        long assistantVersionId,
        int skillOrder,
        String name,
        String description,
        String instruction,
        String sourceSha256) {
}
