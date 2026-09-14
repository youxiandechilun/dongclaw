package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlipayTradeRefundEnvelope(
        @JsonProperty("alipay_trade_refund_response") AlipayTradeRefundResponse response,
        String sign) {
}
