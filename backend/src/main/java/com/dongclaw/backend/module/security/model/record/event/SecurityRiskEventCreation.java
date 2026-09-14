package com.dongclaw.backend.module.security.model.record.event;

import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;

import java.time.OffsetDateTime;

public record SecurityRiskEventCreation(
        String publicId,
        RiskEventType eventType,
        SecurityRiskLevel riskLevel,
        String subjectType,
        String subjectReference,
        String businessCode,
        String sourcePublicId,
        RiskEventStatus status,
        OffsetDateTime occurredAt) {
}
