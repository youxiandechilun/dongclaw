package com.dongclaw.backend.common.web;

import java.time.OffsetDateTime;

public record AdminPrincipal(
        long administratorId,
        long sessionId,
        String administratorPublicId,
        String displayName,
        String accessToken,
        OffsetDateTime accessExpiresAt) {
}
