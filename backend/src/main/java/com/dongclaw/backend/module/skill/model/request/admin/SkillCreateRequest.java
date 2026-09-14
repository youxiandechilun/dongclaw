package com.dongclaw.backend.module.skill.model.request.admin;

import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SkillCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String skillKey,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String categoryId,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 255) String summary,
        @NotBlank @Size(max = 10000) String description,
        @Size(max = 1024) String iconUrl,
        @NotBlank @Size(max = 100) String publisher,
        boolean publisherVerified,
        @NotNull SkillPermissionLevel permissionLevel) {
}
