package com.dongclaw.backend.module.ai.model.model;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

public record AiModelCreation(
        String publicId,
        String modelKey,
        long modelVersion,
        long connectionVersionId,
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
        long createdBy) {
}
