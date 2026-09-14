package com.dongclaw.backend.module.message.model.configuration;

import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;

import java.time.OffsetDateTime;

public record MessageConfigurationRecord(
        long id,
        String publicId,
        long providerId,
        String providerPublicId,
        MessageProviderCode providerCode,
        String providerName,
        MessageChannelType channelType,
        long configurationVersion,
        MessageConfigurationStatus status,
        String accessKeyId,
        String credentialPublicId,
        String smsSignature,
        String loginTemplateCode,
        String bindPhoneTemplateCode,
        String securityAlertTemplateCode,
        String testPhoneNumber,
        String testPhoneMasked,
        String testPhoneHash,
        int verificationCodeLength,
        int verificationExpiresSeconds,
        int resendAfterSeconds,
        int phoneHourlyLimit,
        int phoneDailyLimit,
        int ipHourlyLimit,
        int ipDailyLimit,
        int maxVerificationFailures,
        int verificationLockSeconds,
        long unitCostMicrosYuan,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public VerificationPolicy verificationPolicy() {
        return new VerificationPolicy(
                verificationCodeLength,
                verificationExpiresSeconds,
                resendAfterSeconds,
                phoneHourlyLimit,
                phoneDailyLimit,
                ipHourlyLimit,
                ipDailyLimit,
                maxVerificationFailures,
                verificationLockSeconds);
    }
}
