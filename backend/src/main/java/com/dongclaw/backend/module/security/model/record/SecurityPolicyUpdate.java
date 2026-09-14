package com.dongclaw.backend.module.security.model.record;

import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;

import java.time.OffsetDateTime;

public record SecurityPolicyUpdate(
        long id, SecurityRiskLevel riskLevel, String subject,
        Integer windowSeconds, Integer maxAttempts, Integer lockSeconds,
        Long amountThresholdFen, Boolean requireMfa, Integer retentionDays,
        String validationCode, String validationMessage,
        OffsetDateTime lastValidatedAt, long version) {
}
