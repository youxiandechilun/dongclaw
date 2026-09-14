package com.dongclaw.backend.module.ai.model.monitoring;

import java.time.OffsetDateTime;

public record AiMonitoringSummaryRecord(
        long activeConnectionCount,
        long activeModelCount,
        long activeRouteCount,
        long activeBillingRuleCount,
        long runningTaskCount,
        long failedTaskCount24h,
        long requestCount24h,
        long failedRequestCount24h,
        long unknownCostRecordCount24h,
        long unhealthyConnectionCount,
        OffsetDateTime latestSnapshotAt) {
}
