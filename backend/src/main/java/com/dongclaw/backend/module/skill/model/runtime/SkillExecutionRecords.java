package com.dongclaw.backend.module.skill.model.runtime;

public final class SkillExecutionRecords {

    private SkillExecutionRecords() {
    }

    public record Package(
            long installationId,
            long skillVersionId,
            String skillName,
            String semanticVersion,
            byte[] packageContent) {
    }

    public record Instruction(
            String skillName,
            String semanticVersion,
            String instruction) {
    }
}
