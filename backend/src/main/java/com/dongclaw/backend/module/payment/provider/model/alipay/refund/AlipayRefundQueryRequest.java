package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayRefundQueryRequest(
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("out_request_no") String outRequestNumber) {
}
