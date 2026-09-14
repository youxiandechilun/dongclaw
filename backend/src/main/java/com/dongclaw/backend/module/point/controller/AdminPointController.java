package com.dongclaw.backend.module.point.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.point.model.request.PointTransactionPageQuery;
import com.dongclaw.backend.module.point.model.request.UserPointAdjustmentRequest;
import com.dongclaw.backend.module.point.model.response.PointAdjustmentResponse;
import com.dongclaw.backend.module.point.model.response.PointTransactionListItemResponse;
import com.dongclaw.backend.module.point.service.AdminPointService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1")
public class AdminPointController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AdminPointService adminPointService;

    public AdminPointController(AdminPointService adminPointService) {
        this.adminPointService = adminPointService;
    }

    @GetMapping("/point-transactions")
    public ApiResponse<PageResult<PointTransactionListItemResponse>> page(
            @Valid PointTransactionPageQuery query) {
        return ApiResponse.success(adminPointService.page(query));
    }

    @GetMapping("/users/{userId}/point-transactions")
    public ApiResponse<PageResult<PointTransactionListItemResponse>> pageByUser(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @Valid PointTransactionPageQuery query) {
        return ApiResponse.success(adminPointService.pageByUser(userId, query));
    }

    @PostMapping("/users/{userId}/point-adjustments")
    public ApiResponse<PointAdjustmentResponse> adjust(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key 不能为空")
            @Size(max = 128, message = "Idempotency-Key 最长 128 个字符")
            String idempotencyKey,
            @Valid @RequestBody UserPointAdjustmentRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(adminPointService.adjust(
                userId,
                request,
                idempotencyKey,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
