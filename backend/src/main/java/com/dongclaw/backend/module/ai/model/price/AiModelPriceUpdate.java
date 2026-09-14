package com.dongclaw.backend.module.ai.model.price;

import java.time.OffsetDateTime;

public record AiModelPriceUpdate(
        long id,
        String currency,
        Long inputCostPerMillionMinor,
        Long outputCostPerMillionMinor,
        Long imageCostMinor,
        Long videoSecondCostMinor,
        OffsetDateTime effectiveAt,
        long version) {
}
