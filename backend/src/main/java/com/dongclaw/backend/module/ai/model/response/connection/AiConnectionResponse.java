package com.dongclaw.backend.module.ai.model.response.connection;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;

import java.time.OffsetDateTime;

public record AiConnectionResponse(
        String configurationId,
        String connectionId,
        String connectionKey,
        String displayName,
        String configurationVersion,
        AiConfigurationStatus status,
        AiConnectionProtocol protocol,
        String baseUri,
        String apiKeyCredentialId,
        String validationModelIdentifier,
        int requestTimeoutMs,
        int maximumConcurrency,
        String warningBalanceMinor,
        String currency,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
