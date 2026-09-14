package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.PaymentConfigurationCreateRequest;
import com.dongclaw.backend.module.payment.model.request.PaymentConfigurationUpdateRequest;
import com.dongclaw.backend.module.payment.model.response.PaymentConfigurationResponse;
import com.dongclaw.backend.module.payment.service.PaymentConfigurationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/payment-channel-configurations")
public class PaymentConfigurationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentConfigurationService configurationService;

    public PaymentConfigurationController(PaymentConfigurationService configurationService) {
        this.configurationService = configurationService;
    }

    @GetMapping
    public ApiResponse<PageResult<PaymentConfigurationResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(configurationService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentConfigurationResponse>> create(
            @Valid @RequestBody PaymentConfigurationCreateRequest request,
            HttpServletRequest servletRequest) {
        final PaymentConfigurationResponse response = configurationService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{configurationId}")
    public ApiResponse<PaymentConfigurationResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId) {
        return ApiResponse.success(configurationService.detail(configurationId));
    }

    @PatchMapping("/{configurationId}")
    public ApiResponse<PaymentConfigurationResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody PaymentConfigurationUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.update(
                configurationId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/validate")
    public ApiResponse<PaymentConfigurationResponse> validateConfiguration(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.validate(
                configurationId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/publish")
    public ApiResponse<PaymentConfigurationResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.publish(
                configurationId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/disable")
    public ApiResponse<PaymentConfigurationResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.disable(
                configurationId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/restore-as-draft")
    public ResponseEntity<ApiResponse<PaymentConfigurationResponse>> restoreAsDraft(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        final PaymentConfigurationResponse response = configurationService.restoreAsDraft(
                configurationId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }
}
