package com.dongclaw.backend.module.skill.model.response;

import com.dongclaw.backend.module.skill.model.enums.SkillInstallationStatus;

import java.time.OffsetDateTime;
import java.util.List;

public final class ClientSkillResponses {

    private ClientSkillResponses() {
    }

    public record Category(String categoryId, String label, long count) {
    }

    public record CategoryCatalog(
            List<Category> categories,
            long installedCount,
            long updatableCount) {
    }

    public record Summary(
            String skillId,
            String name,
            String summary,
            String iconUrl,
            String publisher,
            boolean publisherVerified,
            String version,
            List<String> tags,
            String installState,
            boolean requiresPoints,
            boolean compatibleWithMyAssistants) {
    }

    public record Permission(String key, String label, String explanation) {
    }

    public record Example(String title, String body) {
    }

    public record Changelog(
            String version, String note, OffsetDateTime releasedAt) {
    }

    public record Detail(
            String skillId,
            String name,
            String summary,
            String iconUrl,
            String publisher,
            boolean publisherVerified,
            String version,
            List<String> tags,
            String installState,
            boolean requiresPoints,
            boolean compatibleWithMyAssistants,
            String description,
            List<String> scenarios,
            List<Example> examples,
            List<Permission> permissions,
            List<String> requiredLocalTools,
            boolean accessesNetwork,
            List<String> supportedInputs,
            List<String> supportedOutputs,
            List<String> estimatedPointsRange,
            List<String> dependencies,
            List<String> conflicts,
            List<Changelog> changelog,
            boolean signatureVerified,
            String securityNote,
            String packageSizeBytes) {
    }

    public record InstallCheckItem(
            String key,
            String label,
            boolean passed,
            String reason,
            String conflictingSkillId,
            String conflictingSkillName,
            String overlappingCapability) {
    }

    public record InstallCheckResult(
            boolean installable, List<InstallCheckItem> checks) {
    }

    public record InstallTarget(
            String assistantId,
            String assistantType,
            String name,
            String roleSummary,
            String avatarUrl,
            long installedSkillCount,
            String installState,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record InstallationCreated(String installationId) {
    }

    public record UpdateStarted(List<String> installationIds) {
    }

    public record InstallStep(
            String key,
            String label,
            String state,
            Integer progressPercent) {
    }

    public record InstallProgress(
            String installationId,
            String skillId,
            String skillName,
            String targetAssistantName,
            String packageSizeBytes,
            List<InstallStep> steps,
            String failureReason) {
    }

    public record InstallPoll(
            String state,
            InstallProgress payload,
            Integer nextPollAfterMs) {
    }

    public record InstalledSkill(
            String installationId,
            String skillId,
            String name,
            String iconUrl,
            String version,
            String latestVersion,
            String capabilitySummary,
            boolean enabled,
            boolean conflicted,
            String conflictReason,
            OffsetDateTime installedAt) {
    }

    public record InstalledGroup(
            String assistantId,
            String assistantType,
            String assistantName,
            String assistantAvatarUrl,
            List<InstalledSkill> skills) {
    }

    public record UpdateCheck(long updatableCount) {
    }

    public record PackageContent(
            byte[] content,
            String mediaType,
            String fileName,
            String sha256) {
    }
}
