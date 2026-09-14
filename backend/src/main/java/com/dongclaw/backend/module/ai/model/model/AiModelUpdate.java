package com.dongclaw.backend.module.ai.model.model;

public record AiModelUpdate(
        long id,
        long connectionVersionId,
        String displayName,
        String providerModelIdentifier,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        boolean toolCalling,
        Long maximumInputUnits,
        Long maximumOutputUnits,
        long version) {
}
