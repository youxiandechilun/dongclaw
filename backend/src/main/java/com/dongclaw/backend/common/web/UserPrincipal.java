package com.dongclaw.backend.common.web;

import java.time.OffsetDateTime;

public record UserPrincipal(
        long userId,
        long sessionId,
        String userPublicId,
        String sessionPublicId,
        OffsetDateTime accessExpiresAt) {
}
