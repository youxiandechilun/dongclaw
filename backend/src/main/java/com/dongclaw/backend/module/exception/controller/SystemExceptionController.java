package com.dongclaw.backend.module.exception.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.exception.model.ExceptionModels;
import com.dongclaw.backend.module.exception.service.SystemExceptionService;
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
@RequestMapping("/api/admin/v1/exceptions")
public class SystemExceptionController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SystemExceptionService exceptionService;

    public SystemExceptionController(SystemExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @GetMapping
    public ApiResponse<PageResult<ExceptionModels.ListItem>> page(@Valid PageQuery query) {
        return ApiResponse.success(exceptionService.page(query));
    }

    @GetMapping("/{exceptionId}")
    public ApiResponse<ExceptionModels.Detail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String exceptionId) {
        return ApiResponse.success(exceptionService.detail(exceptionId));
    }

    @PostMapping("/{exceptionId}/resolve")
    public ApiResponse<ExceptionModels.Detail> resolve(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String exceptionId,
            @Valid @RequestBody ExceptionModels.ActionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(exceptionService.resolve(
                exceptionId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{exceptionId}/ignore")
    public ApiResponse<ExceptionModels.Detail> ignore(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String exceptionId,
            @Valid @RequestBody ExceptionModels.ActionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(exceptionService.ignore(
                exceptionId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{exceptionId}/watch")
    public ApiResponse<ExceptionModels.Detail> watch(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String exceptionId,
            @Valid @RequestBody ExceptionModels.ActionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(exceptionService.watch(
                exceptionId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
