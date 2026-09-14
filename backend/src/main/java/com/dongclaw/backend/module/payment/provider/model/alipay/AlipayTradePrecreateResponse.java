package com.dongclaw.backend.module.payment.provider.model.alipay;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AlipayTradePrecreateResponse(
        String code,
        String msg,
        @JsonProperty("sub_code") String subCode,
        @JsonProperty("qr_code") String qrCode,
        @JsonProperty("out_trade_no") String outTradeNumber) {
}
