package com.dongclaw.backend.module.message.model.response;

import java.time.OffsetDateTime;

public record SendVerificationCodeResponse(
        String maskedPhoneNumber,
        int resendAfterSeconds,
        OffsetDateTime expiresAt) {
}
