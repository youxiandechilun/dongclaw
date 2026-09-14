package com.dongclaw.backend.module.message.model.configuration;

public record MessageConfigurationUpdate(
        long id,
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
        long version) {
}
