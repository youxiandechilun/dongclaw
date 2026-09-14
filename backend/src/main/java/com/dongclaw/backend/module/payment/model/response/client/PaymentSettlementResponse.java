package com.dongclaw.backend.module.payment.model.response.client;

import com.dongclaw.backend.module.payment.model.response.ClientRechargeOrderResponse;

public record PaymentSettlementResponse(
        ClientRechargeOrderResponse order,
        String creditedPoints,
        String balanceAfter,
        String failureReason) {
}
