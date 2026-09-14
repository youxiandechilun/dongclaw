package com.dongclaw.backend.module.ai.model.usage;

import java.time.OffsetDateTime;

public record AiUsageRecord(
        long id,
        String publicId,
        long taskId,
        String taskPublicId,
        Long stageId,
        String stagePublicId,
        long connectionVersionId,
        String connectionConfigurationPublicId,
        long modelId,
        String modelPublicId,
        String modelName,
        Long priceVersionId,
        String priceVersionPublicId,
        String providerRequestId,
        String providerChargeId,
        Long inputUnits,
        Long outputUnits,
        Integer imageCount,
        Long videoSeconds,
        AiCostBasis costBasis,
        Long costMinor,
        String currency,
        Long latencyMs,
        boolean succeeded,
        String resultCode,
        OffsetDateTime occurredAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
