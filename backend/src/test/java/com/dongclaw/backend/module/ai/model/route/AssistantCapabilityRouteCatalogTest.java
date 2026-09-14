package com.dongclaw.backend.module.ai.model.route;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantCapabilityRouteCatalogTest {

    @Test
    void shouldExposeFourExecutableRoutesForEveryDongclawScene() {
        assertThat(AssistantCapabilityRouteCatalog.BASE_SCENES).hasSize(10);
        assertThat(AssistantCapabilityRouteCatalog.BASE_SCENES)
                .allSatisfy(scene -> assertThat(
                        AssistantCapabilityRouteCatalog.requiredRoutes(scene.code()))
                        .extracting(AssistantCapabilityRouteCatalog.RequiredRoute::capability)
                        .containsExactly(
                                AiSceneCapability.TEXT_GENERATION,
                                AiSceneCapability.IMAGE_UNDERSTANDING,
                                AiSceneCapability.IMAGE_GENERATION,
                                AiSceneCapability.VIDEO_GENERATION));
    }

    @Test
    void shouldRecoverBaseSceneFromMediaRoute() {
        assertThat(AssistantCapabilityRouteCatalog.baseScene(
                "DOCUMENT_WORK_IMAGE_GENERATION")).isEqualTo("DOCUMENT_WORK");
        assertThat(AssistantCapabilityRouteCatalog.baseScene(
                "DOCUMENT_WORK_VIDEO_GENERATION")).isEqualTo("DOCUMENT_WORK");
        assertThat(AssistantCapabilityRouteCatalog.requiredRoutes("CLIENT_TASK_TEXT"))
                .hasSize(4);
    }
}
