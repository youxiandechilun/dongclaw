package com.dongclaw.backend.module.payment.model.response;

import java.time.OffsetDateTime;

public record PaymentIntentResponse(
        String orderId,
        String orderNumber,
        String channelLabel,
        String amountFen,
        String qrCodeImageUrl,
        OffsetDateTime expiresAt) {
}
