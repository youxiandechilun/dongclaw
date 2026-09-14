package com.dongclaw.backend.module.assistant.model.custom;

import java.time.OffsetDateTime;

public final class CustomAssistantRecords {

    private CustomAssistantRecords() {
    }

    public record Assistant(
            long id,
            String publicId,
            long userId,
            long wizardSessionId,
            String name,
            String normalizedName,
            long avatarResourceId,
            String avatarResourcePublicId,
            long avatarResourceVersion,
            String runtimeSceneCode,
            String runtimeBillingRuleKey,
            String rolePositioning,
            CustomAssistantStatus status,
            int installedSkillCount,
            long version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record RoleVersion(
            long id,
            String publicId,
            long assistantId,
            String assistantPublicId,
            long configurationVersion,
            String rolePositioning,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference,
            String greeting,
            String roleInstruction,
            RoleUpdatedBy lastUpdatedBy,
            OffsetDateTime updatedAt) {
    }

    public record RoleItem(RoleItemType itemType, int sortOrder, String itemText) {
    }

    public record RoleExample(
            String publicId,
            String userMessage,
            String assistantReply,
            int sortOrder) {
    }

    public record CreationReplay(
            long assistantId,
            String assistantPublicId,
            String requestFingerprint) {
    }
}
