package com.dongclaw.backend.module.avatar.model.request.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AvatarGroupBatchUpdateRequest(
        @NotEmpty @Size(max = 100) List<@Valid Item> groups) {

    public AvatarGroupBatchUpdateRequest {
        groups = groups == null ? List.of() : List.copyOf(groups);
    }

    public record Item(
            @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String groupId,
            @NotBlank @Size(max = 64) String label,
            @Min(0) @Max(100000) int sortOrder,
            boolean enabled,
            @Pattern(regexp = "[0-9]+") String version) {
    }
}
