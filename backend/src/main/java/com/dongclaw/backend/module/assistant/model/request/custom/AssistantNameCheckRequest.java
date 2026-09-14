package com.dongclaw.backend.module.assistant.model.request.custom;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantNameCheckRequest(
        @NotBlank @Size(max = 64) String name) {
}
