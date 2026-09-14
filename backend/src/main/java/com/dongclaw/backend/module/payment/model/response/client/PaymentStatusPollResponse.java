package com.dongclaw.backend.module.payment.model.response.client;

import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;

public record PaymentStatusPollResponse(
        RechargeOrderStatus state,
        PaymentSettlementResponse payload,
        Integer nextPollAfterMs) {
}
