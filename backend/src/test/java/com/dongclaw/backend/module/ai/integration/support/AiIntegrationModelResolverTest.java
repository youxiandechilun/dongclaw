package com.dongclaw.backend.module.ai.integration.support;

import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.provider.model.AiProviderModelDescriptor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AiIntegrationModelResolverTest {

    private final AiProviderTemplateCatalog catalog = new AiProviderTemplateCatalog();
    private final AiIntegrationModelResolver resolver = new AiIntegrationModelResolver();

    @Test
    void shouldPreferDiscoveredTextModelAndAppendKnownMediaModels() {
        final AiProviderTemplate provider = catalog.required(AiProviderCode.VOLCENGINE_ARK);

        final List<AiIntegrationModelSpec> models = resolver.resolve(
                provider,
                List.of(new AiProviderModelDescriptor("ep-custom-text", "业务文本接入点")),
                null,
                true);

        assertThat(models).extracting(AiIntegrationModelSpec::providerIdentifier)
                .contains("ep-custom-text", "doubao-seedream-5-0-pro-260628",
                        "doubao-seedance-2-5-260628");
        assertThat(resolver.validationModel(provider, models, null))
                .isEqualTo("ep-custom-text");
    }

    @Test
    void shouldUseKnownCapabilitiesAndNotGuessUnknownModelsByName() {
        final AiProviderTemplate provider = catalog.required(AiProviderCode.VOLCENGINE_ARK);

        final List<AiIntegrationModelSpec> models = resolver.resolve(provider, List.of(
                new AiProviderModelDescriptor("doubao-seedream-5-0-pro-260628", "生图模型"),
                new AiProviderModelDescriptor("company-image-v1", "未知模型")),
                "company-image-v1", false);

        assertThat(models).filteredOn(item -> item.providerIdentifier()
                        .equals("doubao-seedream-5-0-pro-260628"))
                .singleElement().matches(AiIntegrationModelSpec::imageGeneration);
        assertThat(models).filteredOn(item -> item.providerIdentifier()
                        .equals("company-image-v1"))
                .singleElement().matches(AiIntegrationModelSpec::textGeneration)
                .matches(item -> !item.supportsMedia());
    }
}
