package com.dongclaw.backend.module.channel.model.command;

import com.dongclaw.backend.module.channel.model.ChannelEnums;

import java.time.OffsetDateTime;

public final class ChannelCommands {

    private ChannelCommands() {
    }

    public record CreateChannel(
            String publicId, ChannelEnums.PlatformKey platformKey, long createdBy) {
    }

    public record CreateVersion(
            String publicId, long channelId, long configurationVersion,
            String name, ChannelEnums.Environment environment, String iconUrl,
            String externalIdentifier, long credentialId, String gatewayBaseUrl,
            String callbackPath, boolean allowPrivateChat, boolean allowGroupChat,
            int rateLimitPerMinute, long createdBy) {
    }

    public record UpdateVersion(
            long id, String name, ChannelEnums.Environment environment, String iconUrl,
            String externalIdentifier, long credentialId, String gatewayBaseUrl,
            String callbackPath, boolean allowPrivateChat, boolean allowGroupChat,
            int rateLimitPerMinute, long version) {
    }

    public record CreateBindingSession(
            String publicId, long userId, long channelId, long channelVersionId,
            String tokenHash, String idempotencyKeyHash, String requestFingerprint,
            OffsetDateTime expiresAt) {
    }

    public record CreateBinding(
            String publicId, long userId, long channelId, long bindingSessionId,
            String platformIdentityHash, String maskedIdentity) {
    }

    public record CreatePresence(
            String publicId, long userId, long deviceId, String connectionTokenHash,
            String clientVersion, boolean selfCheckPassed,
            OffsetDateTime lastHeartbeatAt, OffsetDateTime expiresAt) {
    }

    public record CreateEvent(
            String publicId, long channelId, String platformEventIdHash,
            String eventType, OffsetDateTime occurredAt) {
    }

    public record CreateTask(
            String publicId, long channelId, long bindingId, long userId,
            long presenceSessionId, String platformEventIdHash,
            ChannelEnums.TaskSourceType sourceType, String contentSha256,
            String assistantPublicId) {
    }
}
