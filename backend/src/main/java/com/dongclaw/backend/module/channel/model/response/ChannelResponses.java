package com.dongclaw.backend.module.channel.model.response;

import com.dongclaw.backend.module.channel.model.ChannelEnums;

import java.time.OffsetDateTime;
import java.util.List;

public final class ChannelResponses {

    private ChannelResponses() {
    }

    public record AdminListItem(
            String channelId, String name, ChannelEnums.PlatformKey platform,
            ChannelEnums.Environment environment, ChannelEnums.ConfigurationStatus status,
            ChannelEnums.ValidationStatus callbackStatus, List<String> messagePermissions,
            OffsetDateTime lastValidatedAt, OffsetDateTime lastReceivedAt,
            OffsetDateTime lastSentAt, long onlineClients, String version) {
    }

    public record AdminDetail(
            String channelId, String configurationId, String name,
            ChannelEnums.PlatformKey platform, ChannelEnums.Environment environment,
            ChannelEnums.ConfigurationStatus status, String iconUrl,
            String externalIdentifier, String credentialId, String credentialMaskedSummary,
            String gatewayBaseUrl, String callbackUrl, boolean allowPrivateChat,
            boolean allowGroupChat, int rateLimitPerMinute, List<String> messagePermissions,
            ChannelEnums.ValidationStatus validationStatus, String validationErrorCode,
            OffsetDateTime lastValidatedAt, OffsetDateTime publishedAt,
            String version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record ClientChannel(
            String channelId, String platformKey, String platformLabel,
            String iconUrl, boolean bound, String maskedIdentity,
            OffsetDateTime boundAt, boolean available, String unavailableReason) {
    }

    public record Overview(
            List<ClientChannel> channels,
            boolean clientOnline,
            String clientOnlineNote) {
    }

    public record BindingQr(
            String bindingSessionId, String channelId, String platformLabel,
            String qrCodeImageUrl, OffsetDateTime expiresAt,
            List<String> steps, String securityNote) {
    }

    public record BindingIdentity(
            String maskedNickname, String maskedAccountTail,
            String platformAvatarUrl) {
    }

    public record BindingPoll(
            ChannelEnums.BindingStatus state,
            BindingIdentity payload,
            Integer nextPollAfterMs) {
    }

    public record Presence(
            String presenceSessionId, String connectionToken,
            OffsetDateTime expiresAt) {
    }

    public record TestMessage(
            boolean accepted, String providerMessageId, String resultCode) {
    }

    public record CallbackAcknowledgement(
            boolean accepted, boolean duplicate, String resultCode) {
    }

    public record AdminBinding(
            String bindingId, String userId, String channelId,
            ChannelEnums.PlatformKey platform, String channelName,
            String maskedIdentity, String status, String riskStatus,
            OffsetDateTime lastUsedAt, OffsetDateTime boundAt,
            OffsetDateTime updatedAt, String version) {
    }

    public record TaskDispatch(
            String taskId, String presenceSessionId,
            ChannelEnums.TaskStatus status, boolean duplicate) {
    }

    public record TaskMetadata(
            String taskId, String channelId, ChannelEnums.PlatformKey platform,
            String channelName, String bindingId, String userId,
            String presenceSessionId, ChannelEnums.TaskSourceType sourceType,
            String contentSha256, String assistantId, String aiTaskId,
            ChannelEnums.TaskStatus status, String estimatedPoints,
            String settledPoints, String durationMs, String errorCode,
            OffsetDateTime clientConfirmedAt, OffsetDateTime startedAt,
            OffsetDateTime completedAt, OffsetDateTime createdAt,
            OffsetDateTime updatedAt, String version) {
    }
}
