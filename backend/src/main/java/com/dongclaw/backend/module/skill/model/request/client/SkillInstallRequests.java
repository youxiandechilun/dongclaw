package com.dongclaw.backend.module.skill.model.request.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class SkillInstallRequests {

    private SkillInstallRequests() {
    }

    public record Targets(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String skillId,
            @NotEmpty @Size(max = 20)
            List<@Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String> assistantIds) {
    }

    public record Toggle(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String installationId,
            boolean enabled) {
    }

    public record InstallationReference(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String installationId) {
    }

    public record Complete(
            @NotBlank @Pattern(regexp = "[0-9a-f]{64}") String packageSha256,
            @NotBlank @Size(max = 32) String installedVersion) {
    }
}
