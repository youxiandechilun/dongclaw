package com.dongclaw.backend.module.ai.model.monitoring;

import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;

public record AiCostAmountRecord(
        AiCostBasis costBasis,
        String currency,
        long costMinor) {
}
