package com.dongclaw.backend.module.security.model.response;

import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;

import java.time.OffsetDateTime;

public record SecurityRiskEventResponse(
        String recordId, RiskEventType type, SecurityRiskLevel riskLevel,
        String subjectType, String subject, String businessCode,
        String sourceId, RiskEventStatus status, OffsetDateTime occurredAt,
        OffsetDateTime resolvedAt, String version) {
}
