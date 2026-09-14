package com.dongclaw.backend.module.auth.model.response;

import java.time.OffsetDateTime;

public record AdminSessionResponse(
        String administratorId,
        String displayName,
        String accessToken,
        OffsetDateTime expiresAt) {
}
