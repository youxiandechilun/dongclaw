package com.dongclaw.backend.module.ai.integration.controller;

import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.integration.model.AiProviderDefinitionResponse;
import com.dongclaw.backend.module.ai.integration.service.AiIntegrationService;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiIntegrationControllerTest {

    @Test
    void shouldReturnProviderCatalogWithoutCredentialFields() {
        final AiIntegrationService service = mock(AiIntegrationService.class);
        when(service.providers()).thenReturn(List.of(new AiProviderDefinitionResponse(
                AiProviderCode.VOLCENGINE_ARK, "火山方舟", "多模型服务",
                "https://ark.cn-beijing.volces.com/api/v3/",
                AiConnectionProtocol.OPENAI_COMPATIBLE, false, false,
                "doubao-test", List.of("文本生成", "图片生成"))));

        final var response = new AiIntegrationController(service).providers();

        assertThat(response.data()).hasSize(1);
        assertThat(response.data().getFirst().displayName()).isEqualTo("火山方舟");
        assertThat(response.data().getFirst().supportedCapabilities())
                .containsExactly("文本生成", "图片生成");
    }
}
