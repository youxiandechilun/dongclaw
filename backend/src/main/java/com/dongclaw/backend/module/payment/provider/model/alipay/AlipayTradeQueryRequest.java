package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradeQueryRequest(
        @JsonProperty("out_trade_no") String outTradeNumber) {
}
