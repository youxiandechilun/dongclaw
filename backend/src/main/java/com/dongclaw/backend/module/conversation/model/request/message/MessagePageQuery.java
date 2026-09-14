package com.dongclaw.backend.module.conversation.model.request.message;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record MessagePageQuery(
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String beforeMessageId,
        @Min(1) @Max(100) Integer pageSize) {

    public MessagePageQuery {
        if (pageSize == null) {
            pageSize = 20;
        }
    }
}
