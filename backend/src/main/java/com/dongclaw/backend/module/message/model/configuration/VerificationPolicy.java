package com.dongclaw.backend.module.message.model.configuration;

public record VerificationPolicy(
        int codeLength,
        int expiresSeconds,
        int resendAfterSeconds,
        int phoneHourlyLimit,
        int phoneDailyLimit,
        int ipHourlyLimit,
        int ipDailyLimit,
        int maxFailures,
        int lockSeconds) {
}
