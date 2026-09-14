package com.dongclaw.backend.module.conversation.model.request.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameSessionRequest(
        @NotBlank @Size(max = 128) String title) {

    public RenameSessionRequest {
        title = title == null ? null : title.strip();
    }
}
