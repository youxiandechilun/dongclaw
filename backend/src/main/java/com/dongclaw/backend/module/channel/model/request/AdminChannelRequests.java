package com.dongclaw.backend.module.channel.model.request;

import com.dongclaw.backend.module.channel.model.ChannelEnums;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AdminChannelRequests {

    private AdminChannelRequests() {
    }

    public record Save(
            @NotNull ChannelEnums.PlatformKey platformKey,
            @NotBlank @Size(max = 64) String name,
            @NotNull ChannelEnums.Environment environment,
            @Size(max = 1024) String iconUrl,
            @NotBlank @Size(max = 255) String externalIdentifier,
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String credentialId,
            @NotBlank @Size(max = 1024) String gatewayBaseUrl,
            @NotBlank @Pattern(regexp = "/[A-Za-z0-9_./-]{1,254}") String callbackPath,
            boolean allowPrivateChat,
            boolean allowGroupChat,
            @Min(1) @Max(10000) int rateLimitPerMinute,
            @NotEmpty @Size(max = 30) List<@Valid Permission> permissions) {

        public Save {
            permissions = List.copyOf(permissions);
        }
    }

    public record Permission(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String key,
            @NotBlank @Size(max = 100) String label) {
    }

    public record TestMessage(
            @NotBlank @Size(max = 255) String registeredConversationId,
            @NotBlank @Size(max = 500) String content) {
    }

    public record RevokeBinding(
            @NotBlank @Size(max = 500) String reason) {
    }
}
