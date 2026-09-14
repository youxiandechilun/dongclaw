package com.dongclaw.backend.module.payment.model.response;

public record PaymentChannelOptionResponse(
        String channelId,
        String label,
        boolean available,
        String unavailableReason) {
}
