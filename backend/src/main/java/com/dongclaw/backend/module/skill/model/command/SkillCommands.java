package com.dongclaw.backend.module.skill.model.command;

import com.dongclaw.backend.module.skill.model.enums.SkillItemType;
import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import com.dongclaw.backend.module.skill.model.enums.SkillRelationType;

public final class SkillCommands {

    private SkillCommands() {
    }

    public record CreateCategory(
            String publicId,
            String categoryKey,
            String label,
            int sortOrder,
            long createdBy) {
    }

    public record CreateSkill(
            String publicId,
            String skillKey,
            long categoryId,
            String name,
            String summary,
            String description,
            String iconUrl,
            String publisher,
            boolean publisherVerified,
            SkillPermissionLevel permissionLevel,
            long createdBy) {
    }

    public record CreateVersion(
            String publicId,
            long skillId,
            String semanticVersion,
            String minimumClientVersion,
            String packageMediaType,
            long packageSizeBytes,
            String packageSha256,
            byte[] packageContent,
            String signatureAlgorithm,
            String signingPublicKey,
            String signingKeyFingerprint,
            String signatureValue,
            String securityNote,
            boolean accessesNetwork,
            boolean executesLocalCode,
            boolean usesHighCostModel,
            boolean requiresPoints,
            Long minimumEstimatedPoints,
            Long maximumEstimatedPoints,
            String changelogNote,
            long createdBy) {
    }

    public record CreateItem(
            long skillVersionId,
            SkillItemType itemType,
            String itemValue,
            int sortOrder) {
    }

    public record CreateExample(
            long skillVersionId, String title, String body, int sortOrder) {
    }

    public record CreatePermission(
            long skillVersionId,
            String permissionKey,
            String label,
            String explanation,
            int sortOrder) {
    }

    public record CreateRelation(
            long skillVersionId,
            SkillRelationType relationType,
            long relatedSkillId) {
    }
}
