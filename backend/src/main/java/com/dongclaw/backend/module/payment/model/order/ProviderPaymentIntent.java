package com.dongclaw.backend.module.payment.model.order;

import java.time.OffsetDateTime;

public record ProviderPaymentIntent(
        boolean accepted,
        String providerOrderId,
        String qrCodeContent,
        OffsetDateTime expiresAt,
        String resultCode,
        String resultMessage) {
}
