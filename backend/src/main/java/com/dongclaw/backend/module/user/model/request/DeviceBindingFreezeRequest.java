package com.dongclaw.backend.module.user.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceBindingFreezeRequest(
        @NotBlank(message = "冻结原因不能为空")
        @Size(max = 255, message = "冻结原因最长 255 个字符")
        String reason) {
}
