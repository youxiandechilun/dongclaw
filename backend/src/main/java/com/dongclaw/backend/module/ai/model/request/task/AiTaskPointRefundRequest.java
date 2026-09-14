package com.dongclaw.backend.module.ai.model.request.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiTaskPointRefundRequest(
        @NotBlank @Pattern(regexp = "[1-9][0-9]{0,17}") String points,
        @NotBlank @Size(max = 255) String reason) {
}
