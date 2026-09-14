package com.dongclaw.backend.module.message.model.provider;

import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;

import java.time.OffsetDateTime;

public record MessageProviderRecord(
        String publicId,
        MessageProviderCode providerCode,
        String providerName,
        MessageChannelType channelType,
        String activeConfigurationId,
        MessageConfigurationStatus status,
        String smsSignature,
        String loginTemplateCode,
        OffsetDateTime lastValidatedAt,
        long todayDeliveries,
        long todaySuccessfulDeliveries,
        long estimatedCostMicrosYuan,
        Long configurationVersion,
        OffsetDateTime updatedAt) {
}
