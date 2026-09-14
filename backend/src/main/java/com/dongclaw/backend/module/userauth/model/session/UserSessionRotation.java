package com.dongclaw.backend.module.userauth.model.session;

import java.time.OffsetDateTime;

public record UserSessionRotation(
        long sessionId,
        String expectedRefreshTokenHash,
        String accessTokenHash,
        String refreshTokenHash,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime inactiveExpiresAt,
        OffsetDateTime rotatedAt,
        long version) {
}
