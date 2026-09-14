package com.dongclaw.backend.module.ai.integration.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.provider.model.AiProviderModelDescriptor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class AiIntegrationModelResolver {

    private static final int MAXIMUM_IMPORTED_MODELS = 50;

    public List<AiIntegrationModelSpec> resolve(
            AiProviderTemplate provider,
            List<AiProviderModelDescriptor> discovered,
            String requestedValidationModel,
            boolean includeKnownMediaModels) {
        final Map<String, AiIntegrationModelSpec> result = new LinkedHashMap<>();
        final Map<String, AiIntegrationModelSpec> known = new LinkedHashMap<>();
        provider.fallbackModels().forEach(item -> known.put(item.providerIdentifier(), item));
        discovered.stream()
                .filter(item -> validIdentifier(item.identifier()))
                .limit(MAXIMUM_IMPORTED_MODELS)
                .forEach(item -> result.put(item.identifier(), known.getOrDefault(
                        item.identifier(), discoveredText(item))));
        if (result.isEmpty()) {
            provider.fallbackModels().forEach(item -> result.put(item.providerIdentifier(), item));
        } else if (includeKnownMediaModels) {
            provider.fallbackModels().stream()
                    .filter(item -> item.imageGeneration() || item.videoGeneration())
                    .forEach(item -> result.putIfAbsent(item.providerIdentifier(), item));
        }
        final String validationModel = normalize(requestedValidationModel, null);
        if (validationModel != null && !result.containsKey(validationModel)) {
            result.put(validationModel, new AiIntegrationModelSpec(
                    validationModel, validationModel, true, false, false, false,
                    null, null, null, null, null, null, "管理员指定校验模型"));
        }
        if (result.isEmpty()) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CONFIG_INVALID,
                    "服务没有返回模型目录，请填写一个可用的文本校验模型");
        }
        return new ArrayList<>(result.values());
    }

    public String validationModel(
            AiProviderTemplate provider,
            List<AiIntegrationModelSpec> models,
            String requestedValidationModel) {
        final String requested = normalize(requestedValidationModel, null);
        if (requested != null) {
            return requested;
        }
        if (provider.defaultValidationModel() != null && models.stream().anyMatch(
                item -> provider.defaultValidationModel().equals(item.providerIdentifier())
                        && item.textGeneration())) {
            return provider.defaultValidationModel();
        }
        return models.stream().filter(AiIntegrationModelSpec::textGeneration)
                .map(AiIntegrationModelSpec::providerIdentifier).findFirst()
                .orElseThrow(() -> new BusinessException(
                        BusinessCode.AI_SERVICE_CONFIG_INVALID,
                        "没有找到可用于鉴权检测的文本模型"));
    }

    private AiIntegrationModelSpec discoveredText(AiProviderModelDescriptor descriptor) {
        final String identifier = descriptor.identifier();
        final String name = descriptor.displayName() == null || descriptor.displayName().isBlank()
                ? identifier : descriptor.displayName();
        return new AiIntegrationModelSpec(name, identifier, true, false, false, false,
                null, null, null, null, null, null, "服务端模型目录");
    }

    private boolean validIdentifier(String value) {
        return value != null && !value.isBlank() && value.length() <= 128;
    }

    private String normalize(String value, String fallback) {
        final String selected = value == null || value.isBlank() ? fallback : value.strip();
        return selected == null || selected.isBlank() ? null : selected;
    }
}
