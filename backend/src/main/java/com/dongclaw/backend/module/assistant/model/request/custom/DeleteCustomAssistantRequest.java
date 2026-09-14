package com.dongclaw.backend.module.assistant.model.request.custom;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeleteCustomAssistantRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String assistantId,
        @NotBlank @Size(max = 64) String confirmedName) {
}
