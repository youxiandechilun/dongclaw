package com.dongclaw.backend.module.payment.model.configuration;

public record PaymentChannelRecord(
        long id,
        String publicId,
        PaymentChannelCode channelCode,
        String channelName) {
}
