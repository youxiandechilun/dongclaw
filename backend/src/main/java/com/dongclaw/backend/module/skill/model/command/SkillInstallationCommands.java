package com.dongclaw.backend.module.skill.model.command;

public final class SkillInstallationCommands {

    private SkillInstallationCommands() {
    }

    public record CreateBatch(
            String publicId,
            long userId,
            long skillId,
            long skillVersionId,
            String idempotencyKeyHash,
            String requestFingerprint) {
    }

    public record CreateInstallation(
            String publicId,
            long batchId,
            long userId,
            String assistantType,
            Long officialAssistantId,
            Long customAssistantId,
            long skillId,
            long skillVersionId) {
    }

    public record CreateStep(
            long batchId,
            long installationId,
            int stepOrder,
            String stepCode,
            String status,
            Integer progressPercent) {
    }
}
