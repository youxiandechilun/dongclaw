package com.dongclaw.backend.module.userauth.model.response;

import java.time.OffsetDateTime;

public record UserSessionResponse(
        String accessToken,
        String refreshToken,
        OffsetDateTime expiresAt,
        UserProfileResponse profile) {
}
