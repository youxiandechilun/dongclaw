package com.dongclaw.backend.module.payment.provider.model.wechat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WechatTransactionQueryResponse(
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("transaction_id") String transactionId,
        @JsonProperty("trade_state") String tradeState,
        WechatPaymentAmount amount) {
}
