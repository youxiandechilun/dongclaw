package com.dongclaw.backend.module.message.model.request;

import com.dongclaw.backend.module.message.model.configuration.VerificationPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record VerificationPolicyRequest(
        @NotNull @Min(4) @Max(8) Integer codeLength,
        @NotNull @Min(60) @Max(900) Integer expiresSeconds,
        @NotNull @Min(30) @Max(900) Integer resendAfterSeconds,
        @NotNull @Min(1) @Max(20) Integer phoneHourlyLimit,
        @NotNull @Min(1) @Max(100) Integer phoneDailyLimit,
        @NotNull @Min(1) @Max(100) Integer ipHourlyLimit,
        @NotNull @Min(1) @Max(1000) Integer ipDailyLimit,
        @NotNull @Min(1) @Max(10) Integer maxFailures,
        @NotNull @Min(60) @Max(86400) Integer lockSeconds) {

    public VerificationPolicy toPolicy() {
        return new VerificationPolicy(
                codeLength,
                expiresSeconds,
                resendAfterSeconds,
                phoneHourlyLimit,
                phoneDailyLimit,
                ipHourlyLimit,
                ipDailyLimit,
                maxFailures,
                lockSeconds);
    }
}
