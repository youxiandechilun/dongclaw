package com.dongclaw.backend.module.payment.provider.model.wechat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WechatRefundRequest(
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("out_refund_no") String outRefundNumber,
        String reason,
        @JsonProperty("notify_url") String notifyUrl,
        WechatRefundAmount amount) {
}
