package com.dongclaw.backend.module.message.model.response;

import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;

import java.time.OffsetDateTime;

public record MessageTestSendResponse(
        String deliveryId,
        String recipientMasked,
        MessageDeliveryStatus status,
        String providerRequestId,
        String providerMessageId,
        String estimatedCostMicrosYuan,
        OffsetDateTime sentAt) {
}
