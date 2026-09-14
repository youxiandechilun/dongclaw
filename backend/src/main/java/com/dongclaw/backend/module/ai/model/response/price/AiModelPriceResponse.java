package com.dongclaw.backend.module.ai.model.response.price;

import com.dongclaw.backend.module.ai.model.price.AiModelPriceStatus;

import java.time.OffsetDateTime;

public record AiModelPriceResponse(
        String priceVersionId,
        String modelId,
        String modelName,
        String priceVersion,
        AiModelPriceStatus status,
        String currency,
        String inputCostPerMillionMinor,
        String outputCostPerMillionMinor,
        String imageCostMinor,
        String videoSecondCostMinor,
        OffsetDateTime effectiveAt,
        OffsetDateTime publishedAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
