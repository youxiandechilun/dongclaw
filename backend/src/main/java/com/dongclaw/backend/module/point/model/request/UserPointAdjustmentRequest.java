package com.dongclaw.backend.module.point.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserPointAdjustmentRequest(
        @NotBlank(message = "积分变动值不能为空")
        @Pattern(regexp = "-?[0-9]{1,18}", message = "积分变动值必须是有效整数")
        String pointsDelta,
        @NotBlank(message = "调整原因不能为空")
        @Size(max = 255, message = "调整原因最长 255 个字符")
        String reason,
        @NotBlank(message = "业务参考号不能为空")
        @Size(max = 64, message = "业务参考号最长 64 个字符")
        String businessReference,
        @NotBlank(message = "账户版本不能为空")
        @Pattern(regexp = "[0-9]{1,20}", message = "账户版本必须是非负整数")
        String accountVersion) {
}
