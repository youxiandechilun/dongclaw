package com.dongclaw.backend.module.ai.integration.support;

import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;

import java.util.List;

public record AiProviderTemplate(
        AiProviderCode code,
        String displayName,
        String description,
        String defaultBaseUri,
        AiConnectionProtocol protocol,
        boolean baseUriEditable,
        boolean validationModelRequired,
        String defaultValidationModel,
        List<String> capabilities,
        List<AiIntegrationModelSpec> fallbackModels) {
}
