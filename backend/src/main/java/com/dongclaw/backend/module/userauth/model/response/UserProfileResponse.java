package com.dongclaw.backend.module.userauth.model.response;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record UserProfileResponse(
        String userId,
        String nickname,
        String maskedPhoneNumber,
        String avatarUrl,
        UserStatus status,
        boolean profileCompleted,
        boolean deviceBound) {
}
