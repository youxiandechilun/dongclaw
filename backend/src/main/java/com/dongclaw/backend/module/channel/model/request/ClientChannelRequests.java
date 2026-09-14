package com.dongclaw.backend.module.channel.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;

public final class ClientChannelRequests {

    private ClientChannelRequests() {
    }

    public record CreateBinding(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String channelId) {
    }

    public record ConfirmBinding(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String bindingSessionId,
            boolean confirmed) {
    }

    public record Unbind(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String channelId) {
    }

    public record Presence(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String deviceId,
            @NotBlank @Size(max = 32) String clientVersion,
            boolean selfCheckPassed) {
    }

    public record BindingScanCallback(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String channelId,
            @NotBlank @Size(max = 255) String platformEventId,
            @NotBlank @Size(max = 128) String bindingToken,
            @NotBlank @Size(max = 255) String platformUserId,
            @NotBlank @Size(max = 100) String nickname,
            @NotBlank @Size(max = 32) String accountTail,
            @Size(max = 1024) String avatarUrl,
            @jakarta.validation.constraints.NotNull java.time.OffsetDateTime occurredAt) {
    }

    public record PresenceHeartbeat(boolean selfCheckPassed) {
    }

    public record TaskPreflight(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String channelId,
            @NotBlank @Size(max = 255) String platformEventId,
            @NotBlank @Size(max = 255) String platformUserId,
            @jakarta.validation.constraints.NotNull
            com.dongclaw.backend.module.channel.model.ChannelEnums.TaskSourceType sourceType,
            @NotBlank @Pattern(regexp = "[0-9a-f]{64}") String contentSha256,
            @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String assistantId,
            @jakarta.validation.constraints.NotNull java.time.OffsetDateTime occurredAt) {
    }

    public record TaskUpdate(
            @jakarta.validation.constraints.NotNull
            com.dongclaw.backend.module.channel.model.ChannelEnums.TaskStatus status,
            @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String aiTaskId,
            @Min(0) Long estimatedPoints,
            @Min(0) Long settledPoints,
            @Min(0) Long durationMs,
            @Size(max = 64) String errorCode) {
    }
}
