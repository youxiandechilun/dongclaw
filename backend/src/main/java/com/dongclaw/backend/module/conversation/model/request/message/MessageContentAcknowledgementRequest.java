package com.dongclaw.backend.module.conversation.model.request.message;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MessageContentAcknowledgementRequest(
        @NotEmpty @Size(max = 100) List<@Valid Item> messages) {

    public MessageContentAcknowledgementRequest {
        messages = List.copyOf(messages);
    }

    public record Item(
            @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String messageId,
            @Pattern(regexp = "[0-9a-f]{64}") String contentSha256) {
    }
}
