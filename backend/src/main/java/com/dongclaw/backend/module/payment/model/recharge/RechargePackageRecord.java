package com.dongclaw.backend.module.payment.model.recharge;

import java.time.OffsetDateTime;

public record RechargePackageRecord(
        long id,
        String publicId,
        String packageKey,
        long packageVersion,
        RechargePackageStatus status,
        String title,
        long priceFen,
        long basePoints,
        long bonusPoints,
        boolean recommended,
        Integer purchaseLimitPerUser,
        OffsetDateTime effectiveAt,
        OffsetDateTime expiresAt,
        OffsetDateTime publishedAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public long totalPoints() {
        return Math.addExact(basePoints, bonusPoints);
    }
}
