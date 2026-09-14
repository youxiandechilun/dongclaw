package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradePrecreateRequest(
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("total_amount") String totalAmount,
        String subject,
        @JsonProperty("timeout_express") String timeoutExpress) {
}
