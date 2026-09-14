package com.dongclaw.backend.module.message.model.provider;

import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;

public record MessageProviderCatalogRecord(
        long id,
        String publicId,
        MessageProviderCode providerCode,
        String providerName,
        MessageChannelType channelType) {
}
