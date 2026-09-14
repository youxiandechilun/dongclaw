package com.dongclaw.backend.module.payment.provider.model.alipay.refund;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlipayTradeRefundResponse(
        String code,
        String msg,
        @JsonProperty("sub_code") String subCode,
        @JsonProperty("trade_no") String tradeNumber,
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("refund_fee") String refundFee,
        @JsonProperty("fund_change") String fundChange) {
}
