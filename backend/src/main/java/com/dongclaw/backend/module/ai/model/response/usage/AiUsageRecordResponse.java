package com.dongclaw.backend.module.ai.model.response.usage;

import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;

import java.time.OffsetDateTime;

public record AiUsageRecordResponse(
        String usageRecordId,
        String taskId,
        String stageId,
        String connectionConfigurationId,
        String modelId,
        String modelName,
        String priceVersionId,
        String providerRequestId,
        String providerChargeId,
        String inputUnits,
        String outputUnits,
        Integer imageCount,
        String videoSeconds,
        AiCostBasis costBasis,
        String costMinor,
        String currency,
        String latencyMs,
        boolean succeeded,
        String resultCode,
        OffsetDateTime occurredAt,
        OffsetDateTime createdAt) {
}
