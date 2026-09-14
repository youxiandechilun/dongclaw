package com.dongclaw.backend.module.auth.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminProvisioningRequest(
        @NotBlank(message = "管理员登录名不能为空")
        @Size(max = 64, message = "管理员登录名最长 64 个字符")
        String username,
        @NotBlank(message = "管理员口令不能为空")
        @Size(min = 12, max = 128, message = "初始管理员口令长度必须在 12 到 128 个字符之间")
        String password,
        @NotBlank(message = "管理员显示名称不能为空")
        @Size(max = 64, message = "管理员显示名称最长 64 个字符")
        String displayName) {
}
