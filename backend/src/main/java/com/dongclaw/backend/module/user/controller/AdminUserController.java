package com.dongclaw.backend.module.user.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.user.model.request.AdminUserPageQuery;
import com.dongclaw.backend.module.user.model.request.UserStatusActionRequest;
import com.dongclaw.backend.module.user.model.response.AdminUserDetailResponse;
import com.dongclaw.backend.module.user.model.response.AdminUserListItemResponse;
import com.dongclaw.backend.module.user.model.response.UserStatusResponse;
import com.dongclaw.backend.module.user.service.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/users")
public class AdminUserController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminUserListItemResponse>> page(@Valid AdminUserPageQuery query) {
        return ApiResponse.success(adminUserService.page(query));
    }

    @GetMapping("/{userId}")
    public ApiResponse<AdminUserDetailResponse> detail(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId) {
        return ApiResponse.success(adminUserService.detail(userId));
    }

    @PostMapping("/{userId}/freeze")
    public ApiResponse<UserStatusResponse> freeze(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @Valid @RequestBody UserStatusActionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(adminUserService.freeze(
                userId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{userId}/unfreeze")
    public ApiResponse<UserStatusResponse> unfreeze(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @Valid @RequestBody UserStatusActionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(adminUserService.unfreeze(
                userId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
