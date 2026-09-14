package com.dongclaw.backend.module.userauth.model.account;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record PhoneUserCreation(
        String publicId,
        String phone,
        UserStatus status) {
}
