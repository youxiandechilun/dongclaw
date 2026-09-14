package com.dongclaw.backend.module.ai.model.price;

public record AiUsageCostEstimate(
        long priceVersionId,
        long costMinor,
        String currency) {
}
