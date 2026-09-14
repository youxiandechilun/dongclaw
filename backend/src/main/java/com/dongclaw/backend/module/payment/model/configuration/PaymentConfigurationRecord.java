package com.dongclaw.backend.module.payment.model.configuration;

import java.time.OffsetDateTime;

public record PaymentConfigurationRecord(
        long id,
        String publicId,
        long channelId,
        String channelPublicId,
        PaymentChannelCode channelCode,
        String channelName,
        long configurationVersion,
        PaymentConfigurationStatus status,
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
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime lastPaymentAt,
        OffsetDateTime lastCallbackAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
