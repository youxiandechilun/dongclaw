package com.dongclaw.backend.module.ai.integration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiIntegrationCreateRequest(
        @NotNull AiProviderCode providerCode,
        @NotBlank @Size(max = 128) String displayName,
        @Size(max = 1024) String baseUri,
        @NotBlank @Size(max = 4096) String apiKey,
        @Size(max = 128) String validationModelIdentifier,
        @NotNull Boolean setAsDefaultRoutes,
        @NotNull Boolean importKnownMediaModels) {
}
