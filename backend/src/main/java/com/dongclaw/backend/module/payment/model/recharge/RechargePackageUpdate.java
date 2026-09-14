package com.dongclaw.backend.module.payment.model.recharge;

import java.time.OffsetDateTime;

public record RechargePackageUpdate(
        long id,
        String title,
        long priceFen,
        long basePoints,
        long bonusPoints,
        boolean recommended,
        Integer purchaseLimitPerUser,
        OffsetDateTime effectiveAt,
        OffsetDateTime expiresAt,
        long version) {
}
