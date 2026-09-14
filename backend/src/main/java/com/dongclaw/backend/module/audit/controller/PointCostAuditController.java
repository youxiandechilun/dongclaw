package com.dongclaw.backend.module.audit.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.audit.model.PointCostAuditModels;
import com.dongclaw.backend.module.audit.service.PointCostAuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/point-cost-audits")
public class PointCostAuditController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PointCostAuditService auditService;

    public PointCostAuditController(PointCostAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public ApiResponse<PageResult<PointCostAuditModels.AuditResponse>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(auditService.page(query));
    }

    @GetMapping("/{auditId}")
    public ApiResponse<PointCostAuditModels.DetailResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String auditId) {
        return ApiResponse.success(auditService.detail(auditId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PointCostAuditModels.AuditResponse>> create(
            @Valid @RequestBody PointCostAuditModels.CreateRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(
                auditService.create(request, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @GetMapping("/{auditId}/items")
    public ApiResponse<PageResult<PointCostAuditModels.ItemResponse>> items(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String auditId,
            @Valid PointCostAuditModels.ItemQuery query) {
        return ApiResponse.success(auditService.items(auditId, query));
    }

    @PostMapping("/{auditId}/items/{itemId}/resolutions")
    public ApiResponse<PointCostAuditModels.ItemResponse> resolve(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String auditId,
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String itemId,
            @Valid @RequestBody PointCostAuditModels.ResolutionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(auditService.resolve(
                auditId, itemId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
