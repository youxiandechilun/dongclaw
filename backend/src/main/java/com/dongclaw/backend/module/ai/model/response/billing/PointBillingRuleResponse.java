package com.dongclaw.backend.module.ai.model.response.billing;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

import java.time.OffsetDateTime;

public record PointBillingRuleResponse(
        String ruleId,
        String ruleKey,
        String displayName,
        String sceneCode,
        String ruleVersion,
        AiConfigurationStatus status,
        String reservedPoints,
        String basePoints,
        String inputUnitsPerPoint,
        String outputUnitsPerPoint,
        String imagePoints,
        String videoSecondPoints,
        String maximumSettledPoints,
        String failureChargePoints,
        OffsetDateTime publishedAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
