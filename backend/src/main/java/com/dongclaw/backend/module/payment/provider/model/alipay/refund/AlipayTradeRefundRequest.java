package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradeRefundRequest(
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("refund_amount") String refundAmount,
        @JsonProperty("refund_reason") String refundReason,
        @JsonProperty("out_request_no") String outRequestNumber) {
}
