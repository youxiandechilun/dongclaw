package com.dongclaw.backend.module.conversation.model.request.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionSearchQuery(
        @NotBlank @Size(max = 64) String keyword) {

    public SessionSearchQuery {
        keyword = keyword == null ? null : keyword.strip();
    }
}
