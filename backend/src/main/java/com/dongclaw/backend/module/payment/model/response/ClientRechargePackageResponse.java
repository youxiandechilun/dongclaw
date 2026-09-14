package com.dongclaw.backend.module.payment.model.response;

public record ClientRechargePackageResponse(
        String packageId,
        String title,
        String points,
        String bonusPoints,
        String priceFen,
        boolean recommended) {
}
