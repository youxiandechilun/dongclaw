package com.dongclaw.backend.module.supportrequest.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestResponses;
import com.dongclaw.backend.module.supportrequest.service.UserServiceRequestService;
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
@RequestMapping("/api/admin/v1/user-service-requests")
public class AdminUserServiceRequestController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final UserServiceRequestService requestService;

    public AdminUserServiceRequestController(UserServiceRequestService requestService) {
        this.requestService = requestService;
    }

    @GetMapping
    public ApiResponse<PageResult<ServiceRequestResponses.Summary>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(requestService.page(query));
    }

    @GetMapping("/{requestId}")
    public ApiResponse<ServiceRequestResponses.Detail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId) {
        return ApiResponse.success(requestService.detail(requestId));
    }

    @PostMapping("/{requestId}/accept")
    public ApiResponse<ServiceRequestResponses.Detail> accept(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(requestService.accept(
                requestId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{requestId}/processing-records")
    public ApiResponse<ServiceRequestResponses.Detail> addProcessingRecord(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            @Valid @RequestBody ServiceRequestRequests.ProcessingRecord request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(requestService.addProcessingRecord(
                requestId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{requestId}/resolve")
    public ApiResponse<ServiceRequestResponses.Detail> resolve(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            @Valid @RequestBody ServiceRequestRequests.Resolve request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(requestService.resolve(
                requestId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
