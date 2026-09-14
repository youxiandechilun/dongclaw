package com.dongclaw.backend.module.userauth.model.response;

import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;

import java.time.OffsetDateTime;
import java.util.List;

public record UserAuthConfigurationResponse(
        String configurationId,
        String configurationVersion,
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
        String wechatCredentialId,
        String wechatCallbackUri,
        int accessTokenSeconds,
        int refreshTokenSeconds,
        int maxActiveSessions,
        int inactiveSessionSeconds,
        List<RequiredAgreementResponse> requiredAgreements,
        String lastValidationCode,
        String lastValidationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime publishedAt,
        OffsetDateTime disabledAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public UserAuthConfigurationResponse {
        requiredAgreements = List.copyOf(requiredAgreements);
    }
}
