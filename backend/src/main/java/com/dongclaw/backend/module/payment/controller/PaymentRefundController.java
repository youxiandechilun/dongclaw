package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.PaymentRefundRequest;
import com.dongclaw.backend.module.payment.model.response.admin.PaymentRefundResponse;
import com.dongclaw.backend.module.payment.service.refund.PaymentRefundService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1")
public class PaymentRefundController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentRefundService refundService;

    public PaymentRefundController(PaymentRefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping("/recharge-orders/{orderId}/refunds")
    public ApiResponse<PaymentRefundResponse> refund(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String orderId,
            @Valid @RequestBody PaymentRefundRequest request,
            @RequestHeader("X-Idempotency-Key") @Size(min = 8, max = 128) String idempotencyKey,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(refundService.request(
                orderId, request, idempotencyKey, RequestContext.administrator(),
                servletRequest.getRemoteAddr()));
    }

    @PostMapping("/payment-refunds/{refundId}/synchronize")
    public ApiResponse<PaymentRefundResponse> synchronize(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String refundId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(refundService.synchronize(
                refundId, RequestContext.administrator(), servletRequest.getRemoteAddr()));
    }
}
