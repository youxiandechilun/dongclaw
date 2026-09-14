package com.dongclaw.backend.module.auth.model.record;

import java.time.OffsetDateTime;

public record AdminSessionRotation(
        long sessionId,
        String expectedRefreshTokenHash,
        String accessTokenHash,
        String refreshTokenHash,
        String csrfTokenHash,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime rotatedAt) {
}
