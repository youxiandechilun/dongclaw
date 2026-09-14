package com.dongclaw.backend.module.skill.model.request.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SkillVersionCreateRequest(
        @NotBlank @Pattern(regexp = "[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?")
        String semanticVersion,
        @NotBlank @Pattern(regexp = "[0-9]+\\.[0-9]+\\.[0-9]+") String minimumClientVersion,
        @NotBlank @Pattern(regexp = "Ed25519") String signatureAlgorithm,
        @NotBlank @Size(max = 256) String signingPublicKey,
        @NotBlank @Size(max = 256) String signatureValue,
        @Size(max = 500) String securityNote,
        boolean accessesNetwork,
        boolean executesLocalCode,
        boolean usesHighCostModel,
        boolean requiresPoints,
        @Pattern(regexp = "[0-9]+") String minimumEstimatedPoints,
        @Pattern(regexp = "[0-9]+") String maximumEstimatedPoints,
        @NotBlank @Size(max = 1000) String changelogNote,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 255) String> tags,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 255) String> scenarios,
        @NotNull @Size(max = 20) List<@Valid Example> examples,
        @NotNull @Size(max = 20) List<@Valid Permission> permissions,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 255) String> requiredLocalTools,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 255) String> supportedInputs,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 255) String> supportedOutputs,
        @NotNull @Size(max = 20) List<@Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String>
        dependencySkillIds,
        @NotNull @Size(max = 20) List<@Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String>
        conflictSkillIds) {

    public record Example(
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 1000) String body) {
    }

    public record Permission(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String key,
            @NotBlank @Size(max = 100) String label,
            @NotBlank @Size(max = 500) String explanation) {
    }
}
