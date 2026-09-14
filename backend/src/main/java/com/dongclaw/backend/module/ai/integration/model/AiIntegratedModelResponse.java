package com.dongclaw.backend.module.ai.integration.model;

import java.util.List;

public record AiIntegratedModelResponse(
        String modelId,
        String displayName,
        String providerModelIdentifier,
        List<String> capabilities,
        String catalogSource) {
}
