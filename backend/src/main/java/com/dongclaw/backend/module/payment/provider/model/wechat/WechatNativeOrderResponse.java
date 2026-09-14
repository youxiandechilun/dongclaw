package com.dongclaw.backend.module.payment.provider.model.wechat;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WechatNativeOrderResponse(
        @JsonProperty("code_url") String codeUrl) {
}
