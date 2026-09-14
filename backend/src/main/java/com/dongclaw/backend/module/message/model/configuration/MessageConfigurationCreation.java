package com.dongclaw.backend.module.message.model.configuration;

import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;

public record MessageConfigurationCreation(
        String publicId,
        long providerId,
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
        VerificationPolicy verificationPolicy,
        long unitCostMicrosYuan,
        long createdBy) {
}
