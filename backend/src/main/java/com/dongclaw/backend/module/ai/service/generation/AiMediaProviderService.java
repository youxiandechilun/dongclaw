package com.dongclaw.backend.module.ai.service.generation;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.provider.AiAdapterRegistry;
import com.dongclaw.backend.module.ai.provider.model.AiImageUnderstandingRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class AiMediaProviderService {

    private final SecurityCredentialService credentialService;
    private final AiAdapterRegistry adapterRegistry;

    public AiMediaProviderService(
            SecurityCredentialService credentialService,
            AiAdapterRegistry adapterRegistry) {
        this.credentialService = credentialService;
        this.adapterRegistry = adapterRegistry;
    }

    public AiTextGenerationResult understand(
            AiModelRecord model,
            AiConnectionRecord connection,
            String prompt,
            List<String> imageDataUrls,
            int maximumOutputUnits,
            int requestTimeoutMs) {
        return withKey(connection, key -> adapterRegistry.required(connection.protocol())
                .understandImages(connection, key, new AiImageUnderstandingRequest(
                        model.providerModelIdentifier(), prompt, imageDataUrls,
                        maximumOutputUnits, requestTimeoutMs)));
    }

    public AiMediaGenerationResult generateImage(
            AiModelRecord model,
            AiConnectionRecord connection,
            String prompt,
            List<String> referenceImageDataUrls,
            int requestTimeoutMs) {
        return withKey(connection, key -> adapterRegistry.required(connection.protocol())
                .generateImage(connection, key, new AiMediaGenerationRequest(
                        model.providerModelIdentifier(), prompt,
                        referenceImageDataUrls, 0, requestTimeoutMs)));
    }

    public AiMediaGenerationResult generateVideo(
            AiModelRecord model,
            AiConnectionRecord connection,
            String prompt,
            List<String> referenceImageDataUrls,
            int durationSeconds,
            int requestTimeoutMs) {
        return withKey(connection, key -> adapterRegistry.required(connection.protocol())
                .generateVideo(connection, key, new AiMediaGenerationRequest(
                        model.providerModelIdentifier(), prompt,
                        referenceImageDataUrls, durationSeconds, requestTimeoutMs)));
    }

    private <T> T withKey(AiConnectionRecord connection, KeyAction<T> action) {
        char[] apiKey = null;
        try {
            apiKey = credentialService.resolveActive(
                    connection.apiKeyCredentialPublicId(),
                    SecurityCredentialPurpose.AI_SERVICE_API_KEY);
            return action.apply(apiKey);
        } finally {
            if (apiKey != null) Arrays.fill(apiKey, '\0');
        }
    }

    @FunctionalInterface
    private interface KeyAction<T> {
        T apply(char[] apiKey);
    }
}
