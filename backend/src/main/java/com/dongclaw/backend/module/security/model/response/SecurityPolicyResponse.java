package com.dongclaw.backend.module.security.model.response;

import com.dongclaw.backend.module.security.model.enums.SecurityPolicyStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;

import java.time.OffsetDateTime;
import java.util.List;

public record SecurityPolicyResponse(
        String recordId, SecurityPolicyType type, SecurityRiskLevel riskLevel,
        String subject, String policyVersion, OffsetDateTime occurredAt,
        SecurityPolicyStatus status, OffsetDateTime lastValidatedAt,
        String policyKey, Integer windowSeconds, Integer maxAttempts,
        Integer lockSeconds, Long amountThresholdFen, Boolean requireMfa,
        Integer retentionDays, List<String> ipCidrs, String validationCode,
        String validationMessage, OffsetDateTime publishedAt,
        String version, OffsetDateTime updatedAt) {

    public SecurityPolicyResponse {
        ipCidrs = List.copyOf(ipCidrs);
    }
}
