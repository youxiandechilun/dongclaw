package com.dongclaw.backend.module.payment.model.configuration;

import java.time.OffsetDateTime;

public record PaymentConfigurationUpdate(
        long id,
        PaymentEnvironment environment,
        String appId,
        String merchantId,
        String merchantSerialNumber,
        String privateKeyCredentialPublicId,
        String apiSecretCredentialPublicId,
        String providerPublicKey,
        String notifyUri,
        boolean createOrderEnabled,
        boolean refundEnabled,
        OffsetDateTime certificateExpiresAt,
        long version) {
}
