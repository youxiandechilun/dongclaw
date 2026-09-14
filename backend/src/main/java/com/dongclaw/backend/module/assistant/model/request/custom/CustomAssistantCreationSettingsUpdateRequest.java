package com.dongclaw.backend.module.assistant.model.request.custom;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CustomAssistantCreationSettingsUpdateRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String sceneRouteId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String billingRuleId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String runtimeSceneRouteId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String runtimeBillingRuleId,
        @Min(4) @Max(30) int maximumTurns,
        @Min(128) @Max(32768) int maximumOutputUnits,
        @Min(5) @Max(300) int requestTimeoutSeconds,
        @NotBlank @Pattern(regexp = "[0-9]+") String estimatedPoints,
        @Min(0) @Max(20) int avatarFreeRegenerations,
        @Pattern(regexp = "[0-9]+") String version) {
}
