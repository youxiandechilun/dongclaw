package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.RechargePackageCreateRequest;
import com.dongclaw.backend.module.payment.model.request.RechargePackageUpdateRequest;
import com.dongclaw.backend.module.payment.model.response.RechargePackageResponse;
import com.dongclaw.backend.module.payment.service.RechargePackageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/recharge-packages")
public class RechargePackageController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final RechargePackageService packageService;

    public RechargePackageController(RechargePackageService packageService) {
        this.packageService = packageService;
    }

    @GetMapping
    public ApiResponse<PageResult<RechargePackageResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(packageService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RechargePackageResponse>> create(
            @Valid @RequestBody RechargePackageCreateRequest request,
            HttpServletRequest servletRequest) {
        final RechargePackageResponse response = packageService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{packageId}")
    public ApiResponse<RechargePackageResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String packageId) {
        return ApiResponse.success(packageService.detail(packageId));
    }

    @PatchMapping("/{packageId}")
    public ApiResponse<RechargePackageResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String packageId,
            @Valid @RequestBody RechargePackageUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(packageService.update(
                packageId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{packageId}/publish")
    public ApiResponse<RechargePackageResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String packageId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(packageService.publish(
                packageId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @DeleteMapping("/{packageId}")
    public ApiResponse<Void> remove(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String packageId,
            HttpServletRequest servletRequest) {
        packageService.remove(
                packageId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ApiResponse.success(null);
    }

    @PostMapping("/{packageId}/disable")
    public ApiResponse<RechargePackageResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String packageId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(packageService.disable(
                packageId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
