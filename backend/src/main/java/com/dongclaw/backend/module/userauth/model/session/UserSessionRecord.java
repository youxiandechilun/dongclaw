package com.dongclaw.backend.module.userauth.model.session;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

import java.time.OffsetDateTime;

public record UserSessionRecord(
        long sessionId,
        String sessionPublicId,
        long userId,
        String userPublicId,
        String phone,
        String nickname,
        String avatarResourcePublicId,
        UserStatus userStatus,
        boolean profileCompleted,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime inactiveExpiresAt,
        OffsetDateTime revokedAt,
        OffsetDateTime lastUsedAt,
        long version) {
}
