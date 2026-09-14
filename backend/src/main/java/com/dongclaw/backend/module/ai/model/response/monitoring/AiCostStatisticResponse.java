package com.dongclaw.backend.module.ai.model.response.monitoring;

import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;

public record AiCostStatisticResponse(
        String dimensionKey,
        String dimensionName,
        AiCostBasis costBasis,
        String currency,
        String requestCount,
        String succeededCount,
        String inputUnits,
        String outputUnits,
        String imageCount,
        String videoSeconds,
        String costMinor) {
}
