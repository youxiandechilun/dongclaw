package com.dongclaw.backend.module.payment.controller.reconciliation;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.request.reconciliation.CreateReconciliationRequest;
import com.dongclaw.backend.module.payment.model.response.admin.PaymentReconciliationResponse;
import com.dongclaw.backend.module.payment.service.reconciliation.PaymentReconciliationService;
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
@RequestMapping("/api/admin/v1/reconciliations")
public class PaymentReconciliationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentReconciliationService reconciliationService;

    public PaymentReconciliationController(PaymentReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping
    public ApiResponse<PageResult<PaymentReconciliationResponse>> page(
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(reconciliationService.page(query));
    }

    @GetMapping("/{reconciliationId}")
    public ApiResponse<PaymentReconciliationResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String reconciliationId) {
        return ApiResponse.success(reconciliationService.detail(reconciliationId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentReconciliationResponse>> create(
            @Valid @RequestBody CreateReconciliationRequest body,
            HttpServletRequest request) {
        final PaymentReconciliationResponse response = reconciliationService.create(
                body, RequestContext.administrator(), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(response));
    }
}
