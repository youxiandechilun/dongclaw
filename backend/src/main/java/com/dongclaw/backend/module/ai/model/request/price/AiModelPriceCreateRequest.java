package com.dongclaw.backend.module.ai.model.request.price;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.OffsetDateTime;

public record AiModelPriceCreateRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String modelId,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @Pattern(regexp = "[0-9]+") String inputCostPerMillionMinor,
        @Pattern(regexp = "[0-9]+") String outputCostPerMillionMinor,
        @Pattern(regexp = "[0-9]+") String imageCostMinor,
        @Pattern(regexp = "[0-9]+") String videoSecondCostMinor,
        OffsetDateTime effectiveAt) {
}
