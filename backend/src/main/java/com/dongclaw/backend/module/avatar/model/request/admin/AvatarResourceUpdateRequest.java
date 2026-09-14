package com.dongclaw.backend.module.avatar.model.request.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AvatarResourceUpdateRequest(
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String groupId,
        @NotBlank @Size(max = 100) String label,
        @Min(0) @Max(100000) int sortOrder,
        boolean enabled,
        @NotBlank @Pattern(regexp = "[0-9]+") String version) {
}
