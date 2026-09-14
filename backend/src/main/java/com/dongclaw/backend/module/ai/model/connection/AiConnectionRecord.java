package com.dongclaw.backend.module.ai.model.connection;

import java.time.OffsetDateTime;

public record AiConnectionRecord(
        long id,
        String publicId,
        long connectionId,
        String connectionPublicId,
        String connectionKey,
        String displayName,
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
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
