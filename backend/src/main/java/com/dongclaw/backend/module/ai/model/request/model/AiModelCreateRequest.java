package com.dongclaw.backend.module.ai.model.request.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiModelCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String modelKey,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String connectionConfigurationId,
        @NotBlank @Size(max = 128) String displayName,
        @NotBlank @Size(max = 128) String providerModelIdentifier,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        boolean toolCalling,
        @Min(1) Long maximumInputUnits,
        @Min(1) Long maximumOutputUnits) {
}
