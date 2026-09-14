package com.dongclaw.backend.module.skill.model.response;

import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import com.dongclaw.backend.module.skill.model.enums.SkillInstallationStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillVersionStatus;

import java.time.OffsetDateTime;
import java.util.List;

public final class AdminSkillResponses {

    private AdminSkillResponses() {
    }

    public record Category(
            String categoryId,
            String categoryKey,
            String label,
            String status,
            int sortOrder,
            long skillCount,
            String version) {
    }

    public record ListItem(
            String skillId,
            String name,
            String iconUrl,
            String category,
            String publisher,
            String currentVersion,
            SkillStatus status,
            String installedUsers,
            String installations,
            String activeUsers,
            String successRate,
            String averageCost,
            SkillPermissionLevel permissionLevel,
            OffsetDateTime updatedAt) {
    }

    public record Detail(
            String skillId,
            String skillKey,
            String name,
            String category,
            String categoryId,
            String publisher,
            boolean publisherVerified,
            String currentVersion,
            SkillStatus status,
            SkillPermissionLevel permissionLevel,
            String minimumClientVersion,
            String packageDigest,
            String signatureStatus,
            String summary,
            String description,
            String iconUrl,
            List<Version> versions,
            String version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Version(
            String versionId,
            String semanticVersion,
            SkillVersionStatus status,
            String minimumClientVersion,
            String packageSizeBytes,
            String packageDigest,
            String signingKeyFingerprint,
            String signatureStatus,
            String changelogNote,
            OffsetDateTime releasedAt,
            String version) {
    }

    public record UserInstallation(
            String installationId,
            String skillId,
            String skillName,
            String version,
            String latestVersion,
            SkillInstallationStatus status,
            boolean enabled,
            String assistantId,
            String assistantName,
            String installedPackageSha256,
            OffsetDateTime completedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }
}
