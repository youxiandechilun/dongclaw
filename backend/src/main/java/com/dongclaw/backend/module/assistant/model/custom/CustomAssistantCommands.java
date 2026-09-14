package com.dongclaw.backend.module.assistant.model.custom;

public final class CustomAssistantCommands {

    private CustomAssistantCommands() {
    }

    public record CreateAssistant(
            String publicId,
            long userId,
            long wizardSessionId,
            String name,
            String normalizedName,
            long avatarResourceId,
            String runtimeSceneCode,
            String runtimeBillingRuleKey) {
    }

    public record CreateRoleVersion(
            String publicId,
            long assistantId,
            long configurationVersion,
            String rolePositioning,
            String toneAndStyle,
            String defaultDeliveryFormat,
            String workflowPreference,
            String greeting,
            String roleInstruction,
            RoleUpdatedBy lastUpdatedBy) {
    }

    public record CreateRoleItem(
            long roleVersionId,
            RoleItemType itemType,
            int sortOrder,
            String itemText) {
    }

    public record CreateRoleExample(
            String publicId,
            long roleVersionId,
            String userMessage,
            String assistantReply,
            int sortOrder) {
    }

    public record CreateRequest(
            long userId,
            String idempotencyKeyHash,
            String requestFingerprint,
            long assistantId) {
    }
}
