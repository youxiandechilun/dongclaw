package com.dongclaw.backend.module.ai.service.generation;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.provider.AiAdapterRegistry;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.function.Consumer;

@Service
public class AiTextProviderService {

    private final SecurityCredentialService credentialService;
    private final AiAdapterRegistry adapterRegistry;

    public AiTextProviderService(
            SecurityCredentialService credentialService,
            AiAdapterRegistry adapterRegistry) {
        this.credentialService = credentialService;
        this.adapterRegistry = adapterRegistry;
    }

    public AiTextGenerationResult generate(
            AiModelRecord model,
            AiConnectionRecord connection,
            String systemInstruction,
            String userContent,
            int maximumOutputUnits,
            int requestTimeoutMs) {
        char[] apiKey = null;
        try {
            apiKey = credentialService.resolveActive(
                    connection.apiKeyCredentialPublicId(),
                    SecurityCredentialPurpose.AI_SERVICE_API_KEY);
            return adapterRegistry.required(connection.protocol()).generateText(
                    connection, apiKey, new AiTextGenerationRequest(
                            model.providerModelIdentifier(), systemInstruction,
                            userContent, maximumOutputUnits, requestTimeoutMs));
        } finally {
            if (apiKey != null) {
                Arrays.fill(apiKey, '\0');
            }
        }
    }

    public AiTextGenerationResult generateStreaming(
            AiModelRecord model,
            AiConnectionRecord connection,
            String systemInstruction,
            String userContent,
            int maximumOutputUnits,
            int requestTimeoutMs,
            Consumer<String> chunkConsumer) {
        char[] apiKey = null;
        try {
            apiKey = credentialService.resolveActive(
                    connection.apiKeyCredentialPublicId(),
                    SecurityCredentialPurpose.AI_SERVICE_API_KEY);
            return adapterRegistry.required(connection.protocol()).generateTextStreaming(
                    connection, apiKey, new AiTextGenerationRequest(
                            model.providerModelIdentifier(), systemInstruction,
                            userContent, maximumOutputUnits, requestTimeoutMs),
                    chunkConsumer);
        } finally {
            if (apiKey != null) {
                Arrays.fill(apiKey, '\0');
            }
        }
    }
}
