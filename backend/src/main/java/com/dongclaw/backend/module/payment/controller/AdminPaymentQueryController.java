package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentCallbackResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentChannelResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse;
import com.dongclaw.backend.module.payment.service.query.PaymentQueryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1")
public class AdminPaymentQueryController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentQueryService queryService;

    public AdminPaymentQueryController(PaymentQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/payment-channels")
    public ApiResponse<PageResult<AdminPaymentChannelResponse>> channels(
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(queryService.channels(query));
    }

    @GetMapping("/payment-channels/{channelCode}")
    public ApiResponse<AdminPaymentChannelResponse> channel(
            @PathVariable PaymentChannelCode channelCode) {
        return ApiResponse.success(queryService.channel(channelCode));
    }

    @GetMapping("/recharge-orders")
    public ApiResponse<PageResult<AdminRechargeOrderResponse>> orders(
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(queryService.orders(query));
    }

    @GetMapping("/recharge-orders/{orderId}")
    public ApiResponse<AdminRechargeOrderResponse> order(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String orderId) {
        return ApiResponse.success(queryService.order(orderId));
    }

    @GetMapping("/users/{userId}/recharge-orders")
    public ApiResponse<PageResult<AdminRechargeOrderResponse>> userOrders(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String userId,
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(queryService.userOrders(userId, query));
    }

    @GetMapping("/payment-callbacks")
    public ApiResponse<PageResult<AdminPaymentCallbackResponse>> callbacks(
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(queryService.callbacks(query));
    }

    @GetMapping("/payment-callbacks/{callbackId}")
    public ApiResponse<AdminPaymentCallbackResponse> callback(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String callbackId) {
        return ApiResponse.success(queryService.callback(callbackId));
    }

    @PostMapping("/payment-callbacks/{callbackId}/reprocess")
    public ApiResponse<AdminPaymentCallbackResponse> reprocess(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String callbackId,
            HttpServletRequest request) {
        return ApiResponse.success(queryService.reprocess(
                callbackId, RequestContext.administrator(), request.getRemoteAddr()));
    }
}
