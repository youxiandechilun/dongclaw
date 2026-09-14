package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.message.service.MessageAvailabilityService;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.Arrays;

@Service
public class UserAuthDependencyValidationService {

    private final MessageAvailabilityService messageAvailabilityService;
    private final SecurityCredentialService credentialService;

    public UserAuthDependencyValidationService(
            MessageAvailabilityService messageAvailabilityService,
            SecurityCredentialService credentialService) {
        this.messageAvailabilityService = messageAvailabilityService;
        this.credentialService = credentialService;
    }

    public void validate(UserAuthConfigurationRecord configuration) {
        if (configuration.smsEnabled() && !isSmsAvailable()) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                    "手机号登录依赖的短信通道尚未生效");
        }
        if (configuration.wechatEnabled()) {
            validateWechat(configuration);
        }
    }

    public boolean isSmsAvailable() {
        return messageAvailabilityService.isSmsVerificationAvailable();
    }

    public boolean isWechatAvailable(UserAuthConfigurationRecord configuration) {
        try {
            validateWechat(configuration);
            return true;
        } catch (BusinessException exception) {
            return false;
        }
    }

    private void validateWechat(UserAuthConfigurationRecord configuration) {
        if (blank(configuration.wechatAppId())
                || blank(configuration.wechatCredentialPublicId())
                || blank(configuration.wechatCallbackUri())) {
            throw invalid("微信开放平台 AppID、AppSecret 凭据和回调地址必须完整配置");
        }
        final URI callback;
        try {
            callback = URI.create(configuration.wechatCallbackUri());
        } catch (IllegalArgumentException exception) {
            throw invalid("微信登录回调地址无效");
        }
        if (!callback.isAbsolute() || !"https".equalsIgnoreCase(callback.getScheme())
                || callback.getHost() == null) {
            throw invalid("微信登录回调地址必须使用绝对 HTTPS 地址");
        }
        final char[] secret = credentialService.resolveActive(
                configuration.wechatCredentialPublicId(),
                SecurityCredentialPurpose.WECHAT_APP_SECRET);
        try {
            if (secret.length == 0) {
                throw invalid("微信 AppSecret 凭据为空");
            }
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.WECHAT_LOGIN_CONFIG_INVALID, message);
    }
}
