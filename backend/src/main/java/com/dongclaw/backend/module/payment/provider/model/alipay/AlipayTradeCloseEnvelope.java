package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlipayTradeCloseEnvelope(
        @JsonProperty("alipay_trade_close_response") AlipayTradeCloseResponse response,
        String sign) {
}
