package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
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
@RequestMapping("/api/admin/v1/point-billing-rules")
public class PointBillingRuleController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PointBillingRuleService ruleService;

    public PointBillingRuleController(PointBillingRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    public ApiResponse<PageResult<PointBillingRuleResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(ruleService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PointBillingRuleResponse>> create(
            @Valid @RequestBody PointBillingRuleCreateRequest request,
            HttpServletRequest servletRequest) {
        final PointBillingRuleResponse response = ruleService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{ruleId}")
    public ApiResponse<PointBillingRuleResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String ruleId) {
        return ApiResponse.success(ruleService.detail(ruleId));
    }

    @PatchMapping("/{ruleId}")
    public ApiResponse<PointBillingRuleResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String ruleId,
            @Valid @RequestBody PointBillingRuleUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(ruleService.update(
                ruleId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{ruleId}/publish")
    public ApiResponse<PointBillingRuleResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String ruleId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(ruleService.publish(
                ruleId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }
}
