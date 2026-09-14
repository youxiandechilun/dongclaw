package com.dongclaw.backend.module.message.provider;

public class MessageProviderCommunicationException extends RuntimeException {

    public MessageProviderCommunicationException(String message) {
        super(message);
    }

    public MessageProviderCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
