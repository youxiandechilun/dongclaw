package com.dongclaw.backend.module.security.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyUpdateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityPolicyResponse;
import com.dongclaw.backend.module.security.service.SecurityPolicyService;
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
@RequestMapping("/api/admin/v1/security/policies")
public class SecurityPolicyController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SecurityPolicyService policyService;

    public SecurityPolicyController(SecurityPolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping
    public ApiResponse<PageResult<SecurityPolicyResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(policyService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SecurityPolicyResponse>> create(
            @Valid @RequestBody SecurityPolicyCreateRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                policyService.create(request, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @PatchMapping("/{policyId}")
    public ApiResponse<SecurityPolicyResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String policyId,
            @Valid @RequestBody SecurityPolicyUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(policyService.update(
                policyId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{policyId}/publish")
    public ApiResponse<SecurityPolicyResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String policyId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(policyService.publish(
                policyId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
