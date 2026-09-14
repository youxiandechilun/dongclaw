package com.dongclaw.backend.module.ai.integration.model;

import java.util.List;

public record AiIntegrationResultResponse(
        AiIntegrationSummaryResponse integration,
        List<AiIntegratedModelResponse> models,
        List<String> warnings) {
}
