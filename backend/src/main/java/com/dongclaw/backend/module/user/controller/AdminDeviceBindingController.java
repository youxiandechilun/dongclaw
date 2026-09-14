package com.dongclaw.backend.module.user.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.user.model.request.DeviceBindingFreezeRequest;
import com.dongclaw.backend.module.user.model.request.DeviceRebindingApprovalRequest;
import com.dongclaw.backend.module.user.model.response.DeviceBindingResponse;
import com.dongclaw.backend.module.user.model.response.DeviceRebindingApprovalResponse;
import com.dongclaw.backend.module.user.service.DeviceBindingService;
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

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/admin/v1/users/{userId}")
public class AdminDeviceBindingController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final DeviceBindingService deviceBindingService;

    public AdminDeviceBindingController(DeviceBindingService deviceBindingService) {
        this.deviceBindingService = deviceBindingService;
    }

    @GetMapping("/device-bindings")
    public ApiResponse<List<DeviceBindingResponse>> findBindings(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId) {
        return ApiResponse.success(deviceBindingService.findByUser(userId));
    }

    @PostMapping("/device-bindings/{bindingId}/freeze")
    public ApiResponse<DeviceBindingResponse> freezeBinding(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "授权绑定编号格式错误")
            String bindingId,
            @Valid @RequestBody DeviceBindingFreezeRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(deviceBindingService.freeze(
                userId,
                bindingId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/device-rebinding-approvals")
    public ApiResponse<DeviceRebindingApprovalResponse> approveRebinding(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "用户编号格式错误")
            String userId,
            @Valid @RequestBody DeviceRebindingApprovalRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(deviceBindingService.approveRebinding(
                userId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
