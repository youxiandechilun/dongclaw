package com.dongclaw.backend.module.message.model.request;

import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SendVerificationCodeRequest(
        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "1[3-9][0-9]{9}", message = "手机号格式错误")
        String phoneNumber,
        @NotNull(message = "验证码用途不能为空") VerificationPurpose purpose) {
}
