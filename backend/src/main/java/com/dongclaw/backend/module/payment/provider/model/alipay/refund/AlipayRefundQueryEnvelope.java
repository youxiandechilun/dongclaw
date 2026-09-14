package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayRefundQueryEnvelope(
        @JsonProperty("alipay_trade_fastpay_refund_query_response") AlipayRefundQueryResponse response,
        String sign) {
}
