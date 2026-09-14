package com.dongclaw.backend.module.message.model.response;

import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;

import java.time.OffsetDateTime;

public record MessageProviderResponse(
        String providerId,
        MessageProviderCode providerCode,
        String name,
        MessageChannelType channelType,
        String activeConfigurationId,
        MessageConfigurationStatus status,
        String signature,
        String loginTemplateCode,
        OffsetDateTime lastValidatedAt,
        String todayDeliveries,
        String todaySuccessfulDeliveries,
        String successRateBasisPoints,
        String estimatedCostMicrosYuan,
        String configurationVersion,
        OffsetDateTime updatedAt) {
}
