package com.dongclaw.backend.module.skill.model.command;

public record SkillExecutionContextCreation(
        long taskId,
        long installationId,
        long skillVersionId,
        String skillName,
        String semanticVersion,
        String instruction,
        String instructionSha256,
        int sortOrder) {
}
