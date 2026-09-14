package com.dongclaw.backend.module.conversation.model.request.session;

import jakarta.validation.constraints.NotNull;

public record PinSessionRequest(@NotNull Boolean pinned) {
}
