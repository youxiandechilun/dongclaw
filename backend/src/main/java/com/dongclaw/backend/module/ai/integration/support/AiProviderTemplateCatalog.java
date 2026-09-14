package com.dongclaw.backend.module.ai.integration.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.integration.model.AiProviderDefinitionResponse;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiProviderTemplateCatalog {

    private static final List<String> TEXT = List.of("文本生成", "流式输出");
    private static final List<String> MULTIMODAL = List.of(
            "文本生成", "流式输出", "图片理解", "图片生成", "视频生成");

    private final List<AiProviderTemplate> templates = List.of(
            template(AiProviderCode.VOLCENGINE_ARK, "火山方舟", "豆包、DeepSeek、GLM 及图片视频模型",
                    "https://ark.cn-beijing.volces.com/api/v3/",
                    AiConnectionProtocol.OPENAI_COMPATIBLE, false, false,
                    "doubao-seed-2-1-pro-260628", MULTIMODAL, volcengineModels()),
            template(AiProviderCode.DEEPSEEK, "DeepSeek", "DeepSeek 官方文本与推理模型",
                    "https://api.deepseek.com/v1/", AiConnectionProtocol.OPENAI_COMPATIBLE,
                    false, false, "deepseek-chat", TEXT, deepseekModels()),
            template(AiProviderCode.ZHIPU, "智谱开放平台", "GLM 文本和视觉模型",
                    "https://open.bigmodel.cn/api/paas/v4/", AiConnectionProtocol.OPENAI_COMPATIBLE,
                    false, false, "glm-4-plus", List.of("文本生成", "流式输出", "图片理解"),
                    zhipuModels()),
            template(AiProviderCode.ALIBABA_BAILIAN, "阿里云百炼", "通义千问兼容接口",
                    "https://dashscope.aliyuncs.com/compatible-mode/v1/",
                    AiConnectionProtocol.OPENAI_COMPATIBLE, false, false,
                    "qwen-plus", List.of("文本生成", "流式输出", "图片理解"), alibabaModels()),
            template(AiProviderCode.OPENAI_COMPATIBLE, "OpenAI 兼容服务", "支持 /models 与 Chat Completions 的服务",
                    "", AiConnectionProtocol.OPENAI_COMPATIBLE, true, true,
                    null, MULTIMODAL, List.of()),
            template(AiProviderCode.ANTHROPIC_COMPATIBLE, "Anthropic 兼容服务", "支持 Messages API 的文本服务",
                    "", AiConnectionProtocol.ANTHROPIC_COMPATIBLE, true, true,
                    null, TEXT, List.of()));

    public List<AiProviderDefinitionResponse> definitions() {
        return templates.stream().map(value -> new AiProviderDefinitionResponse(
                value.code(), value.displayName(), value.description(), value.defaultBaseUri(),
                value.protocol(), value.baseUriEditable(), value.validationModelRequired(),
                value.defaultValidationModel(), value.capabilities())).toList();
    }

    public AiProviderTemplate required(AiProviderCode code) {
        return templates.stream().filter(item -> item.code() == code).findFirst()
                .orElseThrow(() -> new BusinessException(
                        BusinessCode.AI_SERVICE_CONFIG_INVALID, "暂不支持该 AI 服务商"));
    }

    public AiProviderCode identify(String connectionKey, String baseUri, AiConnectionProtocol protocol) {
        for (AiProviderTemplate template : templates) {
            if (connectionKey.startsWith(template.code().name() + "_")
                    || !template.defaultBaseUri().isBlank()
                    && baseUri.startsWith(template.defaultBaseUri())) {
                return template.code();
            }
        }
        return protocol == AiConnectionProtocol.ANTHROPIC_COMPATIBLE
                ? AiProviderCode.ANTHROPIC_COMPATIBLE : AiProviderCode.OPENAI_COMPATIBLE;
    }

    private static AiProviderTemplate template(
            AiProviderCode code, String name, String description, String baseUri,
            AiConnectionProtocol protocol, boolean editable, boolean modelRequired,
            String defaultModel, List<String> capabilities, List<AiIntegrationModelSpec> models) {
        return new AiProviderTemplate(code, name, description, baseUri, protocol, editable,
                modelRequired, defaultModel, capabilities, models);
    }

    private static List<AiIntegrationModelSpec> volcengineModels() {
        return List.of(
                text("豆包 Seed 2.1 Pro", "doubao-seed-2-1-pro-260628", true, 200_000L, 32_768L, 300L, 1500L),
                text("豆包 Seed 2.1 Turbo", "doubao-seed-2-1-turbo-260628", false, 200_000L, 32_768L, 150L, 750L),
                text("DeepSeek V4 Pro", "deepseek-v4-pro-260425", false, 200_000L, 32_768L, 100L, 1200L),
                text("GLM 5.2", "glm-5-2-260617", false, 200_000L, 32_768L, 200L, 2800L),
                media("豆包 Seedream 5.0 Pro 图片生成", "doubao-seedream-5-0-pro-260628", false, true, false, 60L, null),
                media("豆包 Seedance 2.5 视频生成", "doubao-seedance-2-5-260628", false, false, true, null, 374L));
    }

    private static List<AiIntegrationModelSpec> deepseekModels() {
        return List.of(text("DeepSeek Chat", "deepseek-chat", false, 128_000L, 8_192L, null, null),
                text("DeepSeek Reasoner", "deepseek-reasoner", false, 128_000L, 32_768L, null, null));
    }

    private static List<AiIntegrationModelSpec> zhipuModels() {
        return List.of(text("GLM-4 Plus", "glm-4-plus", false, 128_000L, 16_384L, null, null),
                text("GLM-4V Plus", "glm-4v-plus", true, 16_384L, 4_096L, null, null));
    }

    private static List<AiIntegrationModelSpec> alibabaModels() {
        return List.of(text("通义千问 Plus", "qwen-plus", false, 128_000L, 8_192L, null, null),
                text("通义千问 VL Plus", "qwen-vl-plus", true, 32_000L, 8_192L, null, null));
    }

    private static AiIntegrationModelSpec text(
            String name, String id, boolean vision, Long input, Long output,
            Long inputPrice, Long outputPrice) {
        return new AiIntegrationModelSpec(name, id, true, vision, false, false,
                input, output, inputPrice, outputPrice, null, null, "内置服务商目录");
    }

    private static AiIntegrationModelSpec media(
            String name, String id, boolean vision, boolean image, boolean video,
            Long imagePrice, Long videoPrice) {
        return new AiIntegrationModelSpec(name, id, false, vision, image, video,
                null, null, null, null, imagePrice, videoPrice, "内置服务商目录");
    }
}
