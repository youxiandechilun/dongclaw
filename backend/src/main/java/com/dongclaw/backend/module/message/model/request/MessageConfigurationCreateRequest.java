package com.dongclaw.backend.module.message.model.request;

import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MessageConfigurationCreateRequest(
        @NotNull MessageProviderCode providerCode,
        @NotBlank @Size(max = 128) String accessKeyId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String credentialId,
        @NotBlank @Size(max = 70) String smsSignature,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String loginTemplateCode,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String bindPhoneTemplateCode,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String securityAlertTemplateCode,
        @NotBlank @Pattern(regexp = "1[3-9][0-9]{9}") String testPhoneNumber,
        @NotNull @Min(0) Long unitCostMicrosYuan,
        @Valid @NotNull VerificationPolicyRequest verificationPolicy) {
}
