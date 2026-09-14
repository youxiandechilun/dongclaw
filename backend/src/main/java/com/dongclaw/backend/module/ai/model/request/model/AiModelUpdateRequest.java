package com.dongclaw.backend.module.ai.model.request.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiModelUpdateRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String connectionConfigurationId,
        @NotBlank @Size(max = 128) String displayName,
        @NotBlank @Size(max = 128) String providerModelIdentifier,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        boolean toolCalling,
        @Min(1) Long maximumInputUnits,
        @Min(1) Long maximumOutputUnits,
        @NotNull @Pattern(regexp = "[0-9]+") String version) {
}
