package com.dongclaw.backend.module.payment.model.response;

import com.dongclaw.backend.module.payment.model.recharge.RechargePackageStatus;

import java.time.OffsetDateTime;

public record RechargePackageResponse(
        String packageId,
        String packageKey,
        String packageVersion,
        RechargePackageStatus status,
        String title,
        String priceFen,
        String basePoints,
        String bonusPoints,
        String totalPoints,
        boolean recommended,
        Integer purchaseLimitPerUser,
        OffsetDateTime effectiveAt,
        OffsetDateTime expiresAt,
        OffsetDateTime publishedAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
