package com.dongclaw.backend.module.payment.provider.model.wechat;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WechatNativeOrderRequest(
        String appid,
        String mchid,
        String description,
        @JsonProperty("out_trade_no") String outTradeNumber,
        @JsonProperty("time_expire") String expiresAt,
        @JsonProperty("notify_url") String notifyUrl,
        WechatPaymentAmount amount) {
}
