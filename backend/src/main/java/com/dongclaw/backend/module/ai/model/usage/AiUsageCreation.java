package com.dongclaw.backend.module.ai.model.usage;

import java.time.OffsetDateTime;

public record AiUsageCreation(
        String publicId,
        long taskId,
        Long stageId,
        long connectionVersionId,
        long modelId,
        Long priceVersionId,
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
        OffsetDateTime occurredAt) {
}
