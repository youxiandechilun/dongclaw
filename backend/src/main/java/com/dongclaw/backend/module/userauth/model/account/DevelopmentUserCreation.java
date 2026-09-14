package com.dongclaw.backend.module.userauth.model.account;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record DevelopmentUserCreation(
        String publicId,
        String phone,
        String nickname,
        UserStatus status) {
}
