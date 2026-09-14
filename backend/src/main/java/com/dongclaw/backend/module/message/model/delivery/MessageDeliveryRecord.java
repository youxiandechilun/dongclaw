package com.dongclaw.backend.module.message.model.delivery;

import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;

import java.time.OffsetDateTime;

public record MessageDeliveryRecord(
        long id,
        String publicId,
        String configurationPublicId,
        MessageProviderCode providerCode,
        String templatePublicId,
        MessageDeliveryType deliveryType,
        MessageTemplatePurpose messagePurpose,
        String recipientMasked,
        MessageDeliveryStatus status,
        String providerRequestId,
        String providerMessageId,
        String providerResultCode,
        String providerResultMessage,
        long estimatedCostMicrosYuan,
        String requestId,
        OffsetDateTime sentAt,
        OffsetDateTime failedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
