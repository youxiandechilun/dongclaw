package com.dongclaw.backend.module.message.provider.model;

public record ProviderSendResult(
        boolean accepted,
        String requestId,
        String messageId,
        String providerCode,
        String safeMessage) {
}
