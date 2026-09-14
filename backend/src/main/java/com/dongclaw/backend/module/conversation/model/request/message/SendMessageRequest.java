package com.dongclaw.backend.module.conversation.model.request.message;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SendMessageRequest(
        @NotBlank @Size(max = 100_000) String content,
        @NotNull @Size(max = 20)
        List<@Valid @Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}") String> materialIds) {

    public SendMessageRequest {
        content = content == null ? null : content.strip();
        materialIds = materialIds == null ? null : List.copyOf(materialIds);
    }
}
