package com.dongclaw.backend.module.ai.integration.model;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;

import java.util.List;

public record AiProviderDefinitionResponse(
        AiProviderCode code,
        String displayName,
        String description,
        String defaultBaseUri,
        AiConnectionProtocol protocol,
        boolean baseUriEditable,
        boolean validationModelRequired,
        String defaultValidationModel,
        List<String> supportedCapabilities) {
}
