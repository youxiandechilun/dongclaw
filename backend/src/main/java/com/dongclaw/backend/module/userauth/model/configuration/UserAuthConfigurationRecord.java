package com.dongclaw.backend.module.userauth.model.configuration;

import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;

import java.time.OffsetDateTime;

public record UserAuthConfigurationRecord(
        long id,
        String publicId,
        long configurationVersion,
        UserAuthConfigurationStatus status,
        boolean registrationEnabled,
        boolean loginEnabled,
        boolean smsEnabled,
        boolean wechatEnabled,
        UserLoginMethod defaultMethod,
        boolean allowMethodSwitch,
        boolean autoRegisterPhone,
        boolean autoRegisterWechat,
        String wechatAppId,
        String wechatCredentialPublicId,
        String wechatCallbackUri,
        int accessTokenSeconds,
        int refreshTokenSeconds,
        int maxActiveSessions,
        int inactiveSessionSeconds,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
