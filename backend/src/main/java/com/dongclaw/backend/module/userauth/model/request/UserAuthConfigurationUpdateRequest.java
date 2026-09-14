package com.dongclaw.backend.module.userauth.model.request;

import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UserAuthConfigurationUpdateRequest(
        boolean registrationEnabled,
        boolean loginEnabled,
        boolean smsEnabled,
        boolean wechatEnabled,
        @NotNull UserLoginMethod defaultMethod,
        boolean allowMethodSwitch,
        boolean autoRegisterPhone,
        boolean autoRegisterWechat,
        @Size(max = 128) String wechatAppId,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String wechatCredentialId,
        @Size(max = 1024) String wechatCallbackUri,
        @NotNull @Min(300) @Max(86400) Integer accessTokenSeconds,
        @NotNull @Min(3600) @Max(7776000) Integer refreshTokenSeconds,
        @NotNull @Min(1) @Max(20) Integer maxActiveSessions,
        @NotNull @Min(3600) @Max(31536000) Integer inactiveSessionSeconds,
        @Valid @NotNull @Size(max = 10) List<RequiredAgreementRequest> requiredAgreements,
        @NotNull @Pattern(regexp = "[0-9]+") String version) {

    public UserAuthConfigurationUpdateRequest {
        requiredAgreements = requiredAgreements == null ? null : List.copyOf(requiredAgreements);
    }
}
