package com.dongclaw.backend.module.userauth.model.configuration;

import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;

public record UserAuthConfigurationCreation(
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
        long createdBy) {
}
