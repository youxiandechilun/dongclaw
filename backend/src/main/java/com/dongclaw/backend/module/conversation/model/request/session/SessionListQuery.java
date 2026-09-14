package com.dongclaw.backend.module.conversation.model.request.session;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record SessionListQuery(
        Boolean grouped,
        SessionListScope scope,
        @Min(1) @Max(100) Integer limit,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String assistantId) {
}
