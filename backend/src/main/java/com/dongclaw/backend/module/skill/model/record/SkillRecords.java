package com.dongclaw.backend.module.skill.model.record;

import com.dongclaw.backend.module.skill.model.enums.SkillItemType;
import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import com.dongclaw.backend.module.skill.model.enums.SkillRelationType;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillVersionStatus;

import java.time.OffsetDateTime;

public final class SkillRecords {

    private SkillRecords() {
    }

    public record Category(
            long id,
            String publicId,
            String categoryKey,
            String label,
            String status,
            int sortOrder,
            long skillCount,
            long version) {
    }

    public record Skill(
            long id,
            String publicId,
            String skillKey,
            long categoryId,
            String categoryPublicId,
            String categoryLabel,
            String name,
            String summary,
            String description,
            String iconUrl,
            String publisher,
            boolean publisherVerified,
            SkillPermissionLevel permissionLevel,
            SkillStatus status,
            Long currentVersionId,
            String currentVersionPublicId,
            String currentVersion,
            Boolean requiresPoints,
            Boolean signatureVerified,
            Long packageSizeBytes,
            long installedUsers,
            long installations,
            long activeUsers,
            long version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Version(
            long id,
            String publicId,
            long skillId,
            String skillPublicId,
            String skillName,
            String semanticVersion,
            SkillVersionStatus status,
            String minimumClientVersion,
            String packageMediaType,
            long packageSizeBytes,
            String packageSha256,
            byte[] packageContent,
            String signatureAlgorithm,
            String signingPublicKey,
            String signingKeyFingerprint,
            String signatureValue,
            boolean signatureVerified,
            String securityNote,
            boolean accessesNetwork,
            boolean executesLocalCode,
            boolean usesHighCostModel,
            boolean requiresPoints,
            Long minimumEstimatedPoints,
            Long maximumEstimatedPoints,
            String changelogNote,
            OffsetDateTime releasedAt,
            OffsetDateTime revokedAt,
            long version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Item(SkillItemType itemType, String itemValue, int sortOrder) {
    }

    public record Example(String title, String body, int sortOrder) {
    }

    public record Permission(
            String permissionKey, String label, String explanation, int sortOrder) {
    }

    public record Relation(
            SkillRelationType relationType,
            long relatedSkillId,
            String relatedSkillPublicId,
            String relatedSkillName) {
    }

    public record Changelog(
            String semanticVersion, String changelogNote, OffsetDateTime releasedAt) {
    }
}
