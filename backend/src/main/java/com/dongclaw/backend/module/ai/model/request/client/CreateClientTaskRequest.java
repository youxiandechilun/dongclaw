package com.dongclaw.backend.module.ai.model.request.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateClientTaskRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String sessionId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String messageId,
        boolean localWorkspaceEnabled,
        @NotNull @Size(max = 12) List<@Valid ClientTaskMediaInputRequest> mediaInputs) {

    public CreateClientTaskRequest {
        mediaInputs = mediaInputs == null ? null : List.copyOf(mediaInputs);
    }

    public CreateClientTaskRequest(String sessionId, String messageId) {
        this(sessionId, messageId, false, List.of());
    }

    public CreateClientTaskRequest(
            String sessionId, String messageId, boolean localWorkspaceEnabled) {
        this(sessionId, messageId, localWorkspaceEnabled, List.of());
    }
}
