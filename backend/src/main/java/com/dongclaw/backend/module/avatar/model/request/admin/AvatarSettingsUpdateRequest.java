package com.dongclaw.backend.module.avatar.model.request.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AvatarSettingsUpdateRequest(
        @NotEmpty @Size(max = 2) List<@Pattern(
                regexp = "image/(png|jpeg)") String> allowedMediaTypes,
        @NotBlank @Pattern(regexp = "[0-9]+") String maxFileSizeBytes,
        @Min(1) @Max(10000) int minWidth,
        @Min(1) @Max(10000) int maxWidth,
        @Min(1) @Max(10000) int minHeight,
        @Min(1) @Max(10000) int maxHeight,
        @Min(1) @Max(100) int maxUserUploadsPerDay,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String defaultResourceId,
        @Pattern(regexp = "[0-9]+") String version) {

    public AvatarSettingsUpdateRequest {
        allowedMediaTypes = allowedMediaTypes == null ? List.of() : List.copyOf(allowedMediaTypes);
    }
}
