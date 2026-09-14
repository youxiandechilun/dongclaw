package com.dongclaw.backend.module.channel.provider.model;

import com.dongclaw.backend.module.channel.model.ChannelEnums;

import java.util.List;

public final class ChannelGatewayRequests {

    private ChannelGatewayRequests() {
    }

    public record Validation(
            ChannelEnums.PlatformKey platformKey,
            String externalIdentifier,
            String callbackUrl,
            boolean allowPrivateChat,
            boolean allowGroupChat,
            int rateLimitPerMinute,
            List<String> permissions) {

        public Validation {
            permissions = List.copyOf(permissions);
        }
    }

    public record TestMessage(
            ChannelEnums.PlatformKey platformKey,
            String externalIdentifier,
            String registeredConversationId,
            String content) {
    }
}
