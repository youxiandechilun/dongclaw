package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.channel.model.request.AdminChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelBindingService;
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
@RequestMapping("/api/admin/v1/chat-bindings")
public class AdminChannelBindingController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AdminChannelBindingService bindingService;

    public AdminChannelBindingController(AdminChannelBindingService bindingService) {
        this.bindingService = bindingService;
    }

    @GetMapping
    public ApiResponse<PageResult<ChannelResponses.AdminBinding>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(bindingService.page(query));
    }

    @GetMapping("/{bindingId}")
    public ApiResponse<ChannelResponses.AdminBinding> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String bindingId) {
        return ApiResponse.success(bindingService.detail(bindingId));
    }

    @PostMapping("/{bindingId}/revoke")
    public ApiResponse<ChannelResponses.AdminBinding> revoke(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String bindingId,
            @Valid @RequestBody AdminChannelRequests.RevokeBinding request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(bindingService.revoke(
                bindingId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
