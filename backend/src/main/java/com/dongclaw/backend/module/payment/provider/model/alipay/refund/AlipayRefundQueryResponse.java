package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlipayRefundQueryResponse(
        String code,
        String msg,
        @JsonProperty("sub_code") String subCode,
        @JsonProperty("trade_no") String tradeNumber,
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("out_request_no") String outRequestNumber,
        @JsonProperty("refund_status") String refundStatus) {
}
