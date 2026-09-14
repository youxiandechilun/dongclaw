package com.dongclaw.backend.module.conversation.model.request.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateSessionRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String assistantId) {
}
