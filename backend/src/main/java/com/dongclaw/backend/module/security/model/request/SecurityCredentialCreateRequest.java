package com.dongclaw.backend.module.security.model.request;

import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record SecurityCredentialCreateRequest(
        @NotNull(message = "凭据用途不能为空")
        SecurityCredentialPurpose purpose,
        @NotBlank(message = "凭据值不能为空")
        @Size(max = 4096, message = "凭据值最长 4096 个字符")
        String value,
        @Future(message = "凭据到期时间必须晚于当前时间")
        OffsetDateTime expiresAt) {
}
