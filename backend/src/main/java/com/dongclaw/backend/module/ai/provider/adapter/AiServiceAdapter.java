package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiImageUnderstandingRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiProviderModelDescriptor;

import java.util.List;
import java.util.function.Consumer;

public interface AiServiceAdapter {

    AiConnectionProtocol protocol();

    AiValidationResult validate(AiConnectionRecord connection, char[] apiKey, String modelIdentifier);

    default List<AiProviderModelDescriptor> discoverModels(
            AiConnectionRecord connection, char[] apiKey) {
        return List.of();
    }

    AiTextGenerationResult generateText(
            AiConnectionRecord connection,
            char[] apiKey,
            AiTextGenerationRequest request);

    /**
     * 文本生成流式入口。协议适配器应尽早把提供商增量正文交给调用方。
     * 不支持原生流式的兼容适配器仍会回传完整正文，客户端保持同一增量展示链路。
     */
    default AiTextGenerationResult generateTextStreaming(
            AiConnectionRecord connection,
            char[] apiKey,
            AiTextGenerationRequest request,
            Consumer<String> chunkConsumer) {
        final AiTextGenerationResult result = generateText(connection, apiKey, request);
        chunkConsumer.accept(result.text());
        return result;
    }

    default AiTextGenerationResult understandImages(
            AiConnectionRecord connection,
            char[] apiKey,
            AiImageUnderstandingRequest request) {
        throw new UnsupportedOperationException("当前协议不支持图片理解");
    }

    default AiMediaGenerationResult generateImage(
            AiConnectionRecord connection,
            char[] apiKey,
            AiMediaGenerationRequest request) {
        throw new UnsupportedOperationException("当前协议不支持图片生成");
    }

    default AiMediaGenerationResult generateVideo(
            AiConnectionRecord connection,
            char[] apiKey,
            AiMediaGenerationRequest request) {
        throw new UnsupportedOperationException("当前协议不支持视频生成");
    }

    default AiValidationResult validateImageUnderstanding(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        return new AiValidationResult(false, "AI_IMAGE_UNDERSTANDING_UNSUPPORTED",
                "当前协议适配器不支持图片理解");
    }

    default AiValidationResult validateImageGeneration(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        return new AiValidationResult(false, "AI_IMAGE_GENERATION_UNSUPPORTED",
                "当前协议适配器不支持图片生成");
    }

    default AiValidationResult validateVideoGeneration(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        return new AiValidationResult(false, "AI_VIDEO_GENERATION_UNSUPPORTED",
                "当前协议适配器不支持视频生成");
    }
}
