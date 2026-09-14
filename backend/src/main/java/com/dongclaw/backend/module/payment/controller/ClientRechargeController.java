package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.CreateRechargeOrderRequest;
import com.dongclaw.backend.module.payment.model.response.ClientRechargeOrderResponse;
import com.dongclaw.backend.module.payment.model.response.PaymentIntentResponse;
import com.dongclaw.backend.module.payment.model.response.RechargeCatalogResponse;
import com.dongclaw.backend.module.payment.model.response.client.PaymentStatusPollResponse;
import com.dongclaw.backend.module.payment.service.RechargeOrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/points")
public class ClientRechargeController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final RechargeOrderService orderService;

    public ClientRechargeController(RechargeOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/recharge-catalog")
    public ApiResponse<RechargeCatalogResponse> catalog() {
        return ApiResponse.success(orderService.catalog());
    }

    @PostMapping("/orders")
    public ResponseEntity<ApiResponse<ClientRechargeOrderResponse>> createOrder(
            @Valid @RequestBody CreateRechargeOrderRequest request,
            @RequestHeader("X-Idempotency-Key") @Size(min = 8, max = 128) String idempotencyKey) {
        final ClientRechargeOrderResponse response = orderService.create(
                RequestContext.user(), request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/orders")
    public ApiResponse<PageResult<ClientRechargeOrderResponse>> orders(@Valid PageQuery query) {
        return ApiResponse.success(orderService.page(RequestContext.user(), query));
    }

    @PostMapping("/orders/{orderId}/payment-intent")
    public ApiResponse<PaymentIntentResponse> paymentIntent(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String orderId) {
        return ApiResponse.success(orderService.createPaymentIntent(RequestContext.user(), orderId));
    }

    @GetMapping("/orders/{orderId}/status")
    public ApiResponse<PaymentStatusPollResponse> status(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String orderId) {
        return ApiResponse.success(orderService.status(RequestContext.user(), orderId));
    }

    @PostMapping("/orders/{orderId}/close")
    public ApiResponse<ClientRechargeOrderResponse> close(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String orderId) {
        return ApiResponse.success(orderService.close(RequestContext.user(), orderId));
    }
}
