package com.dongclaw.backend.module.user.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserStatusActionRequest(
        @NotBlank(message = "操作原因不能为空")
        @Size(max = 255, message = "操作原因最长 255 个字符")
        String reason) {
}
