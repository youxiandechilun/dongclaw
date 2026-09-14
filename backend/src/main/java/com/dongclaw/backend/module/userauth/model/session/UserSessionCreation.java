package com.dongclaw.backend.module.userauth.model.session;

import java.time.OffsetDateTime;

public record UserSessionCreation(
        String publicId,
        long userId,
        String accessTokenHash,
        String refreshTokenHash,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime inactiveExpiresAt,
        String clientIpHash,
        OffsetDateTime lastUsedAt) {
}
