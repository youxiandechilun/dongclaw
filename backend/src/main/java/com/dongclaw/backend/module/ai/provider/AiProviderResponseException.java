package com.dongclaw.backend.module.ai.provider;

public class AiProviderResponseException extends RuntimeException {

    private final String resultCode;
    private final boolean retryable;

    public AiProviderResponseException(String resultCode, String message, boolean retryable) {
        super(message);
        this.resultCode = resultCode;
        this.retryable = retryable;
    }

    public String resultCode() {
        return resultCode;
    }

    public boolean retryable() {
        return retryable;
    }
}
