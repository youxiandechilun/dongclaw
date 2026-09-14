package com.dongclaw.backend.module.payment.provider.model.wechat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WechatRefundResponse(
        @JsonProperty("refund_id") String refundId,
        String status,
        @JsonProperty("create_time") String createTime,
        @JsonProperty("success_time") String successTime) {
}
