package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record UserCreation(
        String publicId,
        String email,
        String phone,
        String passwordHash,
        UserStatus status) {
}
