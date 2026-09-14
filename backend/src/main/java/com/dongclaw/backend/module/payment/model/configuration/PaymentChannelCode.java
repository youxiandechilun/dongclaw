package com.dongclaw.backend.module.payment.model.configuration;

public enum PaymentChannelCode {
    WECHAT_PAY("微信支付"),
    ALIPAY("支付宝");

    private final String label;

    PaymentChannelCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
