package com.dongclaw.backend.module.payment.model.recharge;

import java.time.OffsetDateTime;

public record RechargePackageCreation(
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
        long createdBy) {
}
