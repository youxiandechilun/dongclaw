package com.dongclaw.backend.module.ai.model.request.route;

import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AiSceneRouteCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String sceneCode,
        @NotNull AiSceneCapability requiredCapability,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String primaryModelId,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String fallbackModelId,
        @Min(0) @Max(10) int maximumRetries,
        @Min(1) @Max(86400) int taskTimeoutSeconds) {
}
