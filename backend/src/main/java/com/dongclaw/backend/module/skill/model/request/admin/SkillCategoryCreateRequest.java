package com.dongclaw.backend.module.skill.model.request.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SkillCategoryCreateRequest(
        @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String categoryKey,
        @NotBlank @Size(max = 64) String label,
        @Max(100000) int sortOrder) {
}
