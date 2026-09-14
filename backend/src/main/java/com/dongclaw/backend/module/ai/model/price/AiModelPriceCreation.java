package com.dongclaw.backend.module.ai.model.price;

import java.time.OffsetDateTime;

public record AiModelPriceCreation(
        String publicId,
        long modelId,
        long priceVersion,
        String currency,
        Long inputCostPerMillionMinor,
        Long outputCostPerMillionMinor,
        Long imageCostMinor,
        Long videoSecondCostMinor,
        OffsetDateTime effectiveAt,
        long createdBy) {
}
