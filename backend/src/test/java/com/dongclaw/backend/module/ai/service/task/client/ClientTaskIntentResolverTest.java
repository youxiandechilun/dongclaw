package com.dongclaw.backend.module.ai.service.task.client;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientTaskIntentResolverTest {

    private final ClientTaskIntentResolver resolver = new ClientTaskIntentResolver();

    @Test
    void shouldRoutePlainTextToAssistantScene() {
        assertThat(resolver.resolve("整理这份报告", false, "DOCUMENT_WORK"))
                .satisfies(intent -> {
                    assertThat(intent.sceneCode()).isEqualTo("DOCUMENT_WORK");
                    assertThat(intent.taskType()).isEqualTo("TEXT");
                });
    }

    @Test
    void shouldRouteImageAttachmentThroughVisionBeforeText() {
        assertThat(resolver.resolve("分析这张图片", true, "RESEARCH_WORK"))
                .satisfies(intent -> {
                    assertThat(intent.sceneCode()).isEqualTo("RESEARCH_WORK");
                    assertThat(intent.taskType()).isEqualTo("VISION_TEXT");
                    assertThat(intent.inputType()).isEqualTo("VISION_IMAGE");
                });
    }

    @Test
    void shouldRouteImageAndVideoGenerationByCapability() {
        assertThat(resolver.resolve("帮我生成一张图片", false, "CREATIVE_WORK")
                .sceneCode()).isEqualTo("CREATIVE_WORK_IMAGE_GENERATION");
        assertThat(resolver.resolve("把图片动起来做段视频", true, "CREATIVE_WORK")
                .sceneCode()).isEqualTo("CREATIVE_WORK_VIDEO_GENERATION");
    }

    @Test
    void shouldRecognizeNaturalImageCreationRequests() {
        assertImageGeneration("帮我创建一个卡通小龙虾照片");
        assertImageGeneration("生成一张Q版头像");
        assertImageGeneration("给我做一个产品海报");
        assertImageGeneration("设计一张小红书封面");
        assertImageGeneration("制作一幅国潮插画");
        assertImageGeneration("出一张活动宣传图");
    }

    @Test
    void shouldNotTreatImageAnalysisAsImageGeneration() {
        assertThat(resolver.resolve("分析这张照片", true, "CREATIVE_WORK").taskType())
                .isEqualTo("VISION_TEXT");
        assertThat(resolver.resolve("解释图片里的文字", true, "CREATIVE_WORK").taskType())
                .isEqualTo("VISION_TEXT");
        assertThat(resolver.resolve("检查海报是否有错别字", true, "CREATIVE_WORK").taskType())
                .isEqualTo("VISION_TEXT");
    }

    @Test
    void shouldDistinguishTextAndImageGenerationInputs() {
        assertThat(resolver.resolve("生成一只白猫", false, "CREATIVE_WORK").inputType())
                .isEqualTo("TEXT_TO_IMAGE");
        assertThat(resolver.resolve(
                "参考这张图重新生成一张，构图不变", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_IMAGE");
        assertThat(resolver.resolve("生成一段白猫奔跑的视频", false, "CREATIVE_WORK").inputType())
                .isEqualTo("TEXT_TO_VIDEO");
        assertThat(resolver.resolve("用这张图做一段视频", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_VIDEO");
    }

    @Test
    void shouldRecognizeNaturalImageEditingAndMotionRequests() {
        assertThat(resolver.resolve(
                "把这张猫变成白色，其他不要变", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_IMAGE");
        assertThat(resolver.resolve(
                "保持其他不变，把衣服改成红色", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_IMAGE");
        assertThat(resolver.resolve(
                "让图里的人走起来", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_VIDEO");
        assertThat(resolver.resolve(
                "把这张图做成视频", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_VIDEO");
    }

    @Test
    void shouldPreferVisionForReadingExtractionAndNegativeGenerationRequests() {
        assertVision("这张截图报了什么错");
        assertVision("识别图中文字");
        assertVision("比较这两张图片有什么不同");
        assertVision("把图片里的表格转成Excel");
        assertVision("不要生成图片，只分析这张图");
        assertVision("不是让你生成视频，只解释画面");
    }

    @Test
    void shouldStillAllowAnotherExplicitModalityWhenOneIsDenied() {
        assertThat(resolver.resolve(
                "不要生成图片，帮我生成一段视频", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_VIDEO");
        assertThat(resolver.resolve(
                "不要生成视频，帮我生成一张图片", true, "CREATIVE_WORK").inputType())
                .isEqualTo("IMAGE_TO_IMAGE");
    }

    private void assertImageGeneration(String content) {
        assertThat(resolver.resolve(content, false, "CREATIVE_WORK"))
                .satisfies(intent -> {
                    assertThat(intent.sceneCode()).isEqualTo("CREATIVE_WORK_IMAGE_GENERATION");
                    assertThat(intent.taskType()).isEqualTo("IMAGE_GENERATION");
                    assertThat(intent.billingRuleKey()).isEqualTo(
                            ClientTaskIntentResolver.IMAGE_GENERATION_RULE);
                });
    }

    private void assertVision(String content) {
        assertThat(resolver.resolve(content, true, "CREATIVE_WORK"))
                .satisfies(intent -> {
                    assertThat(intent.sceneCode()).isEqualTo("CREATIVE_WORK");
                    assertThat(intent.taskType()).isEqualTo("VISION_TEXT");
                    assertThat(intent.inputType()).isEqualTo("VISION_IMAGE");
                });
    }
}
