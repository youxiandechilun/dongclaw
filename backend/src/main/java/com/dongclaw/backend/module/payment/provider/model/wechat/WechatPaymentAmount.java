package com.dongclaw.backend.module.payment.provider.model.wechat;

public record WechatPaymentAmount(
        long total,
        String currency) {
}
