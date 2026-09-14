package com.dongclaw.backend.module.ai.model.request.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelClientTaskRequest(
        @NotBlank @Size(max = 255) String reason) {

    public CancelClientTaskRequest {
        reason = reason == null ? null : reason.strip();
    }
}
