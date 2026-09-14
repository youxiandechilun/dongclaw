package com.dongclaw.backend.module.ai.model.billing;

public record PointBillingRuleUpdate(
        long id,
        String displayName,
        String sceneCode,
        long reservedPoints,
        long basePoints,
        Long inputUnitsPerPoint,
        Long outputUnitsPerPoint,
        Long imagePoints,
        Long videoSecondPoints,
        long maximumSettledPoints,
        long failureChargePoints,
        long version) {
}
