package com.dongclaw.backend.module.ai.provider;

public class AiProviderCommunicationException extends RuntimeException {

    public AiProviderCommunicationException(String message) {
        super(message);
    }

    public AiProviderCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
