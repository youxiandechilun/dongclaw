package com.dongclaw.backend.module.security.model.record;

import com.dongclaw.backend.module.security.model.enums.SecurityPolicyStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;

import java.time.OffsetDateTime;

public record SecurityPolicyCreation(
        String publicId, String policyKey, long policyVersion,
        SecurityPolicyType policyType, SecurityRiskLevel riskLevel, String subject,
        SecurityPolicyStatus status, Integer windowSeconds, Integer maxAttempts,
        Integer lockSeconds, Long amountThresholdFen, Boolean requireMfa,
        Integer retentionDays, String validationCode, String validationMessage,
        OffsetDateTime lastValidatedAt, long createdBy) {
}
