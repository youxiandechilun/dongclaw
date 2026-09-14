package com.dongclaw.backend.module.payment.model.response;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;

import java.time.OffsetDateTime;

public record PaymentConfigurationResponse(
        String configurationId,
        String channelId,
        PaymentChannelCode channelCode,
        String channelName,
        String configurationVersion,
        PaymentConfigurationStatus status,
        PaymentEnvironment environment,
        String appId,
        String merchantId,
        String merchantSerialNumber,
        String privateKeyCredentialId,
        String apiSecretCredentialId,
        String providerPublicKeyFingerprint,
        String notifyUri,
        boolean createOrderEnabled,
        boolean refundEnabled,
        OffsetDateTime certificateExpiresAt,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime lastPaymentAt,
        OffsetDateTime lastCallbackAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
