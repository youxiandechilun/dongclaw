package com.dongclaw.backend.module.auth.model.record;

import java.time.OffsetDateTime;

public record AdminSessionCreation(
        String publicId,
        long administratorId,
        String accessTokenHash,
        String refreshTokenHash,
        String csrfTokenHash,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime lastUsedAt) {
}
