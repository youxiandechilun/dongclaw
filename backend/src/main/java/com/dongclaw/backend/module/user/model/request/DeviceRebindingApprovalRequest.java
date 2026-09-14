package com.dongclaw.backend.module.user.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeviceRebindingApprovalRequest(
        @NotBlank(message = "原授权绑定编号不能为空")
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}", message = "原授权绑定编号格式错误")
        String sourceBindingId,
        @NotBlank(message = "审批原因不能为空")
        @Size(max = 255, message = "审批原因最长 255 个字符")
        String reason,
        @Min(value = 1, message = "有效时长至少 1 小时")
        @Max(value = 72, message = "有效时长最多 72 小时")
        Integer validHours) {

    public DeviceRebindingApprovalRequest {
        if (validHours == null) {
            validHours = 24;
        }
    }
}
