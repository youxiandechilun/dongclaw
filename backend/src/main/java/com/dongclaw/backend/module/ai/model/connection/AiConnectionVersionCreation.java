package com.dongclaw.backend.module.ai.model.connection;

public record AiConnectionVersionCreation(
        String publicId,
        long connectionId,
        long configurationVersion,
        AiConfigurationStatus status,
        AiConnectionProtocol protocol,
        String baseUri,
        String apiKeyCredentialPublicId,
        String validationModelIdentifier,
        int requestTimeoutMs,
        int maximumConcurrency,
        Long warningBalanceMinor,
        String currency,
        long createdBy) {
}
