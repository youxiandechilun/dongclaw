package com.dongclaw.backend.module.userauth.model.response;

import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;

public record LoginMethodOptionResponse(
        UserLoginMethod method,
        String label,
        boolean enabled,
        boolean isDefault) {
}
