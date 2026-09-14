package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradePrecreateEnvelope(
        @JsonProperty("alipay_trade_precreate_response") AlipayTradePrecreateResponse response,
        String sign) {
}
