package com.dongclaw.backend.module.userauth.model.account;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

import java.time.OffsetDateTime;

public record UserAuthenticationRecord(
        long id,
        String publicId,
        String phone,
        String nickname,
        String avatarResourcePublicId,
        UserStatus status,
        boolean profileCompleted,
        OffsetDateTime lastLoginAt,
        long version) {
}
