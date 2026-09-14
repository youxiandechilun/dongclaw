package com.dongclaw.backend.module.ai.model.price;

import java.time.OffsetDateTime;

public record AiModelPriceRecord(
        long id,
        String publicId,
        long modelId,
        String modelPublicId,
        String modelName,
        long priceVersion,
        AiModelPriceStatus status,
        String currency,
        Long inputCostPerMillionMinor,
        Long outputCostPerMillionMinor,
        Long imageCostMinor,
        Long videoSecondCostMinor,
        OffsetDateTime effectiveAt,
        OffsetDateTime publishedAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
