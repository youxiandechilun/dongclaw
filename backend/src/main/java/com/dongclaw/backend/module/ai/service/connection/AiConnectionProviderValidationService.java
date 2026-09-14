package com.dongclaw.backend.module.ai.service.connection;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.provider.AiAdapterRegistry;
import com.dongclaw.backend.module.ai.support.AiEndpointPolicy;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
public class AiConnectionProviderValidationService {

    private final SecurityCredentialService credentialService;
    private final AiAdapterRegistry adapterRegistry;
    private final AiEndpointPolicy endpointPolicy;

    public AiConnectionProviderValidationService(
            SecurityCredentialService credentialService,
            AiAdapterRegistry adapterRegistry,
            AiEndpointPolicy endpointPolicy) {
        this.credentialService = credentialService;
        this.adapterRegistry = adapterRegistry;
        this.endpointPolicy = endpointPolicy;
    }

    public AiValidationResult validate(AiConnectionRecord connection) {
        return validate(connection, connection.validationModelIdentifier());
    }

    public AiValidationResult validate(AiConnectionRecord connection, String modelIdentifier) {
        endpointPolicy.requirePublicResolution(connection.baseUri());
        final char[] apiKey = credentialService.resolveActive(
                connection.apiKeyCredentialPublicId(), SecurityCredentialPurpose.AI_SERVICE_API_KEY);
        try {
            return adapterRegistry.required(connection.protocol()).validate(
                    connection, apiKey, modelIdentifier);
        } finally {
            Arrays.fill(apiKey, '\0');
        }
    }

    public AiValidationResult validateModel(
            AiConnectionRecord connection, AiModelRecord model) {
        endpointPolicy.requirePublicResolution(connection.baseUri());
        final char[] apiKey = credentialService.resolveActive(
                connection.apiKeyCredentialPublicId(), SecurityCredentialPurpose.AI_SERVICE_API_KEY);
        try {
            final var adapter = adapterRegistry.required(connection.protocol());
            if (model.imageGeneration()) {
                return adapter.validateImageGeneration(
                        connection, apiKey, model.providerModelIdentifier());
            }
            if (model.videoGeneration()) {
                return adapter.validateVideoGeneration(
                        connection, apiKey, model.providerModelIdentifier());
            }
            if (model.imageUnderstanding()) {
                return adapter.validateImageUnderstanding(
                        connection, apiKey, model.providerModelIdentifier());
            }
            return adapter.validate(connection, apiKey, model.providerModelIdentifier());
        } finally {
            Arrays.fill(apiKey, '\0');
        }
    }
}
