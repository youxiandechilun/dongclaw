package com.dongclaw.backend.module.assistant.model.request.custom;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomAssistantRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String wizardSessionId,
        @NotBlank @Size(max = 64) String name,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String avatarResourceId) {
}
