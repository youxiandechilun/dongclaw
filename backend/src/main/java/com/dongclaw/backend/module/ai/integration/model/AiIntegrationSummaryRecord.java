package com.dongclaw.backend.module.ai.integration.model;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;

import java.time.OffsetDateTime;

public record AiIntegrationSummaryRecord(
        String integrationId,
        String configurationId,
        String connectionKey,
        String displayName,
        AiConfigurationStatus status,
        AiConnectionProtocol protocol,
        String baseUri,
        long modelCount,
        long routeCount,
        long pricedModelCount,
        long billingRuleCount,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime updatedAt) {
}
