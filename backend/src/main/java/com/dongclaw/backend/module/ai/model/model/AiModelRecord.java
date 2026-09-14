package com.dongclaw.backend.module.ai.model.model;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

import java.time.OffsetDateTime;

public record AiModelRecord(
        long id,
        String publicId,
        String modelKey,
        long modelVersion,
        long connectionVersionId,
        String connectionConfigurationPublicId,
        String connectionPublicId,
        String connectionName,
        String displayName,
        String providerModelIdentifier,
        AiConfigurationStatus status,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        boolean toolCalling,
        Long maximumInputUnits,
        Long maximumOutputUnits,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime enabledAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
