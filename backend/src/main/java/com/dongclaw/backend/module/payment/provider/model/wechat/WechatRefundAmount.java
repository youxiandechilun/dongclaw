package com.dongclaw.backend.module.payment.provider.model.wechat;

public record WechatRefundAmount(long refund, long total, String currency) {
}
