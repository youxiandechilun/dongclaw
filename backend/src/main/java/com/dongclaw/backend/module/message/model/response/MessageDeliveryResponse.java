package com.dongclaw.backend.module.message.model.response;

import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;

import java.time.OffsetDateTime;

public record MessageDeliveryResponse(
        String deliveryId,
        String configurationId,
        MessageProviderCode providerCode,
        String templateId,
        MessageDeliveryType deliveryType,
        MessageTemplatePurpose purpose,
        String recipientMasked,
        MessageDeliveryStatus status,
        String providerRequestId,
        String providerMessageId,
        String providerResultCode,
        String providerResultMessage,
        String estimatedCostMicrosYuan,
        String requestId,
        OffsetDateTime sentAt,
        OffsetDateTime failedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
