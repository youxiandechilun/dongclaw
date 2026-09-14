package com.dongclaw.backend.module.skill.model.record;

import com.dongclaw.backend.module.skill.model.enums.SkillInstallationStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillInstallStepStatus;

import java.time.OffsetDateTime;

public final class SkillInstallationRecords {

    private SkillInstallationRecords() {
    }

    public record Batch(
            long id,
            String publicId,
            long userId,
            long skillId,
            String skillPublicId,
            String skillName,
            long skillVersionId,
            String semanticVersion,
            String packageSha256,
            long packageSizeBytes,
            String status,
            String idempotencyKeyHash,
            String requestFingerprint,
            String failureReason,
            String targetAssistantName,
            int targetCount,
            long version,
            OffsetDateTime completedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Installation(
            long id,
            String publicId,
            Long batchId,
            long userId,
            String assistantType,
            Long officialAssistantId,
            Long customAssistantId,
            String assistantTargetKey,
            String assistantPublicId,
            String assistantName,
            String assistantAvatarUrl,
            long skillId,
            String skillPublicId,
            String skillName,
            String skillIconUrl,
            long skillVersionId,
            Long pendingSkillVersionId,
            String resumeStatus,
            String semanticVersion,
            String latestVersion,
            String packageSha256,
            long packageSizeBytes,
            SkillInstallationStatus status,
            boolean enabled,
            String installedPackageSha256,
            String idempotencyKeyHash,
            String requestFingerprint,
            String failureReason,
            long version,
            OffsetDateTime completedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Step(
            String stepCode,
            SkillInstallStepStatus status,
            Integer progressPercent) {
    }

    public record Target(
            long id,
            String assistantType,
            String assistantTargetKey,
            String publicId,
            String name,
            String roleSummary,
            String avatarUrl,
            long installedSkillCount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record BatchTarget(Long customAssistantId) {
    }

    public record Conflict(
            String skillPublicId,
            String skillName,
            String overlappingCapability) {
    }
}
