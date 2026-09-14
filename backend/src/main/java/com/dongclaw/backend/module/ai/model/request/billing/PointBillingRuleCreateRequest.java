package com.dongclaw.backend.module.ai.model.request.billing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PointBillingRuleCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String ruleKey,
        @NotBlank @Size(max = 80) String displayName,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String sceneCode,
        @NotBlank @Pattern(regexp = "[0-9]{1,18}") String reservedPoints,
        @NotBlank @Pattern(regexp = "[0-9]{1,18}") String basePoints,
        @Pattern(regexp = "[1-9][0-9]{0,17}") String inputUnitsPerPoint,
        @Pattern(regexp = "[1-9][0-9]{0,17}") String outputUnitsPerPoint,
        @Pattern(regexp = "[1-9][0-9]{0,17}") String imagePoints,
        @Pattern(regexp = "[1-9][0-9]{0,17}") String videoSecondPoints,
        @NotBlank @Pattern(regexp = "[0-9]{1,18}") String maximumSettledPoints,
        @NotBlank @Pattern(regexp = "[0-9]{1,18}") String failureChargePoints) {
}
