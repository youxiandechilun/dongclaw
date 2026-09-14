package com.dongclaw.backend.module.user.model.response;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

import java.time.OffsetDateTime;

public record UserStatusResponse(
        String userId,
        UserStatus status,
        String reason,
        OffsetDateTime changedAt,
        String version) {
}
