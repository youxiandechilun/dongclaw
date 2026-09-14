package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradeQueryResponse(
        String code,
        String msg,
        @JsonProperty("sub_code") String subCode,
        @JsonProperty("sub_msg") String subMessage,
        @JsonProperty("trade_no") String tradeNumber,
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("trade_status") String tradeStatus,
        @JsonProperty("total_amount") String totalAmount) {
}
