package com.dongclaw.backend.module.channel.provider.model;

public final class ChannelGatewayResponses {

    private ChannelGatewayResponses() {
    }

    public record Validation(
            boolean authenticated,
            boolean callbackReachable,
            boolean inboundMessagingAvailable,
            boolean outboundMessagingAvailable,
            String resultCode) {

        public boolean passed() {
            return authenticated && callbackReachable
                    && inboundMessagingAvailable && outboundMessagingAvailable;
        }
    }

    public record TestMessage(
            boolean accepted,
            String providerMessageId,
            String resultCode) {
    }
}
