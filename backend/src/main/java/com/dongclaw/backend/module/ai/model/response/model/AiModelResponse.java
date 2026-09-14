package com.dongclaw.backend.module.ai.model.response.model;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

import java.time.OffsetDateTime;

public record AiModelResponse(
        String modelId,
        String modelKey,
        String modelVersion,
        String connectionConfigurationId,
        String connectionId,
        String connectionName,
        String displayName,
        String providerModelIdentifier,
        AiConfigurationStatus status,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        boolean toolCalling,
        String maximumInputUnits,
        String maximumOutputUnits,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime enabledAt,
        OffsetDateTime disabledAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
