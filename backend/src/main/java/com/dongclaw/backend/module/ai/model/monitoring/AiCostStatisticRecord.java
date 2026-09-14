package com.dongclaw.backend.module.ai.model.monitoring;

import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;

public record AiCostStatisticRecord(
        String dimensionKey,
        String dimensionName,
        AiCostBasis costBasis,
        String currency,
        long requestCount,
        long succeededCount,
        long inputUnits,
        long outputUnits,
        long imageCount,
        long videoSeconds,
        Long costMinor) {
}
