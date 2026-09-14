package com.dongclaw.backend.module.ai.model.connection;

public record AiConnectionCreation(
        String publicId,
        String connectionKey,
        String displayName,
        long createdBy) {
}
