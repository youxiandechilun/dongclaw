package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradeQueryEnvelope(
        @JsonProperty("alipay_trade_query_response") AlipayTradeQueryResponse response,
        String sign) {
}
