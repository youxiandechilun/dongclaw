package com.dongclaw.backend.module.ai.model.billing;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;

public record PointBillingRuleCreation(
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
        long createdBy) {
}
