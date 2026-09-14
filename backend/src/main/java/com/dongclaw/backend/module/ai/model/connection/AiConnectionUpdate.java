package com.dongclaw.backend.module.ai.model.connection;

public record AiConnectionUpdate(
        long id,
        long connectionId,
        String displayName,
        AiConnectionProtocol protocol,
        String baseUri,
        String apiKeyCredentialPublicId,
        String validationModelIdentifier,
        int requestTimeoutMs,
        int maximumConcurrency,
        Long warningBalanceMinor,
        String currency,
        long version) {
}
