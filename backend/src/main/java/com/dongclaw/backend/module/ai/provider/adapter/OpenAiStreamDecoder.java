package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.function.Consumer;

/** 解析 OpenAI Chat Completions 的 SSE 分片并校验流是否完整。 */
final class OpenAiStreamDecoder {

    private final ObjectMapper objectMapper;
    private final StringBuilder text = new StringBuilder();
    private String requestId;
    private Long inputUnits;
    private Long outputUnits;
    private boolean finished;
    private boolean responseObject;
    private boolean reasoningSeen;

    OpenAiStreamDecoder(ObjectMapper objectMapper, String headerRequestId) {
        this.objectMapper = objectMapper;
        this.requestId = blankToNull(headerRequestId);
    }

    void accept(String rawLine, Consumer<String> chunkConsumer) {
        final String line = dataPayload(rawLine);
        if (line == null || line.isBlank()) {
            return;
        }
        if ("[DONE]".equals(line)) {
            finished = true;
            return;
        }
        try {
            final JsonNode node = objectMapper.readTree(line);
            if (node.path("error").isObject()) {
                throw new AiProviderResponseException(
                        "OPENAI_GENERATION_STREAM_ERROR",
                        providerErrorMessage(node.path("error")), true);
            }
            if (node.path("id").isTextual()) {
                requestId = node.path("id").asText();
            }
            readUsage(node.path("usage"));
            final JsonNode firstChoice = node.path("choices").path(0);
            final JsonNode delta = firstChoice.path("delta");
            final JsonNode message = firstChoice.path("message");
            reasoningSeen |= textual(delta.path("reasoning_content"))
                    || textual(message.path("reasoning_content"));
            JsonNode content = delta.path("content");
            if (!content.isTextual()) {
                content = message.path("content");
                responseObject |= content.isTextual();
            }
            if (content.isTextual() && !content.asText().isEmpty()) {
                text.append(content.asText());
                chunkConsumer.accept(content.asText());
            }
            if (firstChoice.path("finish_reason").isTextual()) {
                finished = true;
            }
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务流式分片解析失败", exception);
        }
    }

    Decoded finish() {
        if (requestId == null || text.isEmpty()) {
            final String message = reasoningSeen
                    ? "AI 服务只返回了推理过程，没有返回最终正文"
                    : "AI 服务流式响应缺少结果正文";
            throw new AiProviderResponseException(
                    reasoningSeen ? "OPENAI_GENERATION_REASONING_ONLY"
                            : "OPENAI_GENERATION_RESPONSE_INVALID",
                    message, reasoningSeen);
        }
        if (!finished && !responseObject) {
            throw new AiProviderResponseException(
                    "OPENAI_GENERATION_STREAM_INCOMPLETE",
                    "AI 服务流式响应在完成前中断", true);
        }
        return new Decoded(requestId, text.toString(),
                new AiProviderUsage(inputUnits, outputUnits));
    }

    private void readUsage(JsonNode usage) {
        if (!usage.isObject()) {
            return;
        }
        inputUnits = nullableLong(usage.get("prompt_tokens"));
        outputUnits = nullableLong(usage.get("completion_tokens"));
    }

    private String dataPayload(String rawLine) {
        final String stripped = rawLine == null ? "" : rawLine.strip();
        if (stripped.isBlank() || stripped.startsWith(":")
                || stripped.startsWith("event:") || stripped.startsWith("id:")) {
            return null;
        }
        return stripped.startsWith("data:")
                ? stripped.substring(5).stripLeading() : stripped;
    }

    private String providerErrorMessage(JsonNode error) {
        final String message = error.path("message").asText("").strip();
        return message.isEmpty() ? "AI 服务流式响应返回错误" : message;
    }

    private boolean textual(JsonNode node) {
        return node.isTextual() && !node.asText().isEmpty();
    }

    private Long nullableLong(JsonNode node) {
        return node == null || !node.isNumber() ? null : node.longValue();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    record Decoded(String requestId, String text, AiProviderUsage usage) {
    }
}
