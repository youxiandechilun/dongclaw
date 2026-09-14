package com.dongclaw.backend.module.ai.model.response.monitoring;

import java.time.OffsetDateTime;
import java.util.List;

public record AiMonitoringSummaryResponse(
        String activeConnectionCount,
        String activeModelCount,
        String activeRouteCount,
        String activeBillingRuleCount,
        String runningTaskCount,
        String failedTaskCount24h,
        String requestCount24h,
        String failedRequestCount24h,
        Integer errorRateBasisPoints24h,
        List<AiCostAmountResponse> actualCosts24h,
        List<AiCostAmountResponse> estimatedCosts24h,
        String unknownCostRecordCount24h,
        String unhealthyConnectionCount,
        OffsetDateTime latestSnapshotAt) {
}
