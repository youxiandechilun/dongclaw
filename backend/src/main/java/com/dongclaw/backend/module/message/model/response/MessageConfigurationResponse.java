package com.dongclaw.backend.module.message.model.response;

import com.dongclaw.backend.module.message.model.configuration.VerificationPolicy;
import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;

import java.time.OffsetDateTime;

public record MessageConfigurationResponse(
        String configurationId,
        String providerId,
        MessageProviderCode providerCode,
        String providerName,
        MessageChannelType channelType,
        String configurationVersion,
        MessageConfigurationStatus status,
        String accessKeyId,
        String credentialId,
        String smsSignature,
        String loginTemplateCode,
        String bindPhoneTemplateCode,
        String securityAlertTemplateCode,
        String testPhoneNumberMasked,
        VerificationPolicy verificationPolicy,
        String unitCostMicrosYuan,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
