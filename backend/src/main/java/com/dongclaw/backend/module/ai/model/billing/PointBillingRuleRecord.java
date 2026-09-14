package com.dongclaw.backend.module.ai.model.billing;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

import java.time.OffsetDateTime;

public record PointBillingRuleRecord(
        long id,
        String publicId,
        String ruleKey,
        String displayName,
        String sceneCode,
        long ruleVersion,
        AiConfigurationStatus status,
        long reservedPoints,
        long basePoints,
        Long inputUnitsPerPoint,
        Long outputUnitsPerPoint,
        Long imagePoints,
        Long videoSecondPoints,
        long maximumSettledPoints,
        long failureChargePoints,
        OffsetDateTime publishedAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
