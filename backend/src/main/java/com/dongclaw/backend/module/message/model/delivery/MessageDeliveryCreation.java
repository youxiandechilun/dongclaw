package com.dongclaw.backend.module.message.model.delivery;

import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;

public record MessageDeliveryCreation(
        String publicId,
        long configurationId,
        long templateId,
        MessageDeliveryType deliveryType,
        MessageTemplatePurpose messagePurpose,
        String recipientHash,
        String recipientMasked,
        String requestIpHash,
        MessageDeliveryStatus status,
        long estimatedCostMicrosYuan,
        String requestId) {
}
