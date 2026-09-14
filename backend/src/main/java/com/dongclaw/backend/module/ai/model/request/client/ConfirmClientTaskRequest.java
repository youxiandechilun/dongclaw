package com.dongclaw.backend.module.ai.model.request.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConfirmClientTaskRequest(
        @NotBlank @Pattern(regexp = "[0-9]{1,18}") String acknowledgedPoints) {
}
