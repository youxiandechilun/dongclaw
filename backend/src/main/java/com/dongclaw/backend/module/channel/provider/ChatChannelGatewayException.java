package com.dongclaw.backend.module.channel.provider;

public class ChatChannelGatewayException extends RuntimeException {

    public ChatChannelGatewayException(String message) {
        super(message);
    }

    public ChatChannelGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
