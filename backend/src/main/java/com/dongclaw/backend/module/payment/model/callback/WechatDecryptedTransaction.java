package com.dongclaw.backend.module.payment.model.callback;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WechatDecryptedTransaction(
        String mchid,
        String appid,
        @JsonProperty("out_trade_no") String outTradeNo,
        @JsonProperty("transaction_id") String transactionId,
        @JsonProperty("trade_state") String tradeState,
        @JsonProperty("success_time") String successTime,
        Amount amount) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Amount(long total, String currency) {
    }
}
