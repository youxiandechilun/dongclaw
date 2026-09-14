package com.dongclaw.backend.module.security.model.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record SecurityCredentialRotateRequest(
        @NotBlank(message = "新凭据值不能为空")
        @Size(max = 4096, message = "凭据值最长 4096 个字符")
        String value,
        @NotBlank(message = "轮换原因不能为空")
        @Size(max = 255, message = "轮换原因最长 255 个字符")
        String reason,
        @Future(message = "凭据到期时间必须晚于当前时间")
        OffsetDateTime expiresAt) {
}
