package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlipayTradeCloseResponse(
        String code,
        String msg,
        @JsonProperty("sub_code") String subCode,
        @JsonProperty("trade_no") String tradeNumber,
        @JsonProperty("out_trade_no") String outTradeNumber) {
}
