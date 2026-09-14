package com.dongclaw.backend.module.channel.model.record;

import com.dongclaw.backend.module.channel.model.ChannelEnums;

import java.time.OffsetDateTime;

public final class ChannelRecords {

    private ChannelRecords() {
    }

    public record Identity(long id, String publicId, ChannelEnums.PlatformKey platformKey) {
    }

    public record Configuration(
            long id, String publicId, long channelId, String channelPublicId,
            ChannelEnums.PlatformKey platformKey, long configurationVersion,
            ChannelEnums.ConfigurationStatus status, String name,
            ChannelEnums.Environment environment, String iconUrl,
            String externalIdentifier, long credentialId, String credentialPublicId,
            String credentialMaskedSummary, String gatewayBaseUrl, String callbackPath,
            boolean allowPrivateChat, boolean allowGroupChat, int rateLimitPerMinute,
            ChannelEnums.ValidationStatus validationStatus, String validationErrorCode,
            OffsetDateTime lastValidatedAt, OffsetDateTime publishedAt,
            OffsetDateTime disabledAt, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record Permission(String key, String label) {
    }

    public record Activity(
            OffsetDateTime lastReceivedAt, OffsetDateTime lastSentAt) {
    }

    public record DispatchBinding(long id, String publicId, long userId) {
    }

    public record DispatchPresence(long id, String publicId) {
    }

    public record OverviewItem(
            long channelId, String channelPublicId, long channelVersionId,
            ChannelEnums.PlatformKey platformKey, String channelName, String iconUrl,
            String gatewayBaseUrl, String callbackPath,
            String bindingPublicId, String maskedIdentity,
            OffsetDateTime boundAt) {
    }

    public record BindingSession(
            long id, String publicId, long userId, long channelId,
            String channelPublicId, String channelName, ChannelEnums.PlatformKey platformKey,
            long channelVersionId, String tokenHash, String idempotencyKeyHash,
            String requestFingerprint, ChannelEnums.BindingStatus status,
            String platformIdentityHash, String maskedNickname,
            String maskedAccountTail, String platformAvatarUrl, String failureCode,
            OffsetDateTime expiresAt, OffsetDateTime scannedAt,
            OffsetDateTime confirmedAt, OffsetDateTime completedAt,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record Binding(
            long id, String publicId, long userId, String userPublicId, long channelId,
            String channelPublicId, ChannelEnums.PlatformKey platformKey, String channelName,
            String iconUrl, String maskedIdentity, String status,
            String riskStatus, OffsetDateTime lastUsedAt, OffsetDateTime createdAt,
            OffsetDateTime updatedAt, long version) {
    }

    public record Presence(
            long id, String publicId, long userId, long deviceId,
            String connectionTokenHash, String clientVersion,
            boolean selfCheckPassed, String status, OffsetDateTime lastHeartbeatAt,
            OffsetDateTime expiresAt, long version) {
    }

    public record Task(
            long id, String publicId, long channelId, String channelPublicId,
            ChannelEnums.PlatformKey platformKey, String channelName,
            long bindingId, String bindingPublicId, long userId, String userPublicId,
            long presenceSessionId, String presencePublicId,
            String platformEventIdHash, ChannelEnums.TaskSourceType sourceType,
            String contentSha256, String assistantPublicId, String aiTaskPublicId,
            ChannelEnums.TaskStatus status, Long estimatedPoints, Long settledPoints,
            Long durationMs, String errorCode, OffsetDateTime clientConfirmedAt,
            OffsetDateTime startedAt, OffsetDateTime completedAt,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }
}
