package com.dongclaw.backend.module.message.model.delivery;

public record MessageDeliveryResult(
        String providerRequestId,
        String providerMessageId,
        String providerResultCode,
        String providerResultMessage) {
}
