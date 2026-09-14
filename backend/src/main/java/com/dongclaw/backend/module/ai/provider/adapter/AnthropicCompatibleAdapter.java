package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.anthropic.AnthropicMessage;
import com.dongclaw.backend.module.ai.provider.model.anthropic.AnthropicMessageRequest;
import com.dongclaw.backend.module.ai.provider.model.anthropic.AnthropicMessageResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Component
public class AnthropicCompatibleAdapter implements AiServiceAdapter {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public AnthropicCompatibleAdapter(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    AnthropicCompatibleAdapter(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Override
    public AiConnectionProtocol protocol() {
        return AiConnectionProtocol.ANTHROPIC_COMPATIBLE;
    }

    @Override
    public AiValidationResult validate(
            AiConnectionRecord connection,
            char[] apiKey,
            String modelIdentifier) {
        try {
            final String body = objectMapper.writeValueAsString(new AnthropicMessageRequest(
                    modelIdentifier,
                    1,
                    null,
                    List.of(new AnthropicMessage("user", "Reply with OK."))));
            final HttpRequest request = HttpRequest.newBuilder(
                            URI.create(connection.baseUri()).resolve("messages"))
                    .timeout(Duration.ofMillis(connection.requestTimeoutMs()))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .header("x-api-key", new String(apiKey))
                    .header("anthropic-version", "2023-06-01")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return new AiValidationResult(false,
                        "ANTHROPIC_MESSAGES_HTTP_" + response.statusCode(),
                        "AI 服务最小文本能力请求被拒绝");
            }
            final AnthropicMessageResponse provider = objectMapper.readValue(
                    response.body(), AnthropicMessageResponse.class);
            if (provider.id() == null || provider.content() == null || provider.content().isEmpty()) {
                return new AiValidationResult(false, "ANTHROPIC_RESPONSE_INVALID",
                        "AI 服务最小文本能力响应无效");
            }
            return new AiValidationResult(true, "ANTHROPIC_COMPATIBLE_VALIDATED",
                    "AI 服务鉴权、协议和最小文本能力校验通过");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务校验被中断", exception);
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务连接或响应解析失败", exception);
        }
    }

    @Override
    public AiTextGenerationResult generateText(
            AiConnectionRecord connection,
            char[] apiKey,
            AiTextGenerationRequest request) {
        final long startedNanos = System.nanoTime();
        try {
            final String body = objectMapper.writeValueAsString(new AnthropicMessageRequest(
                    request.modelIdentifier(), request.maximumOutputUnits(),
                    request.systemInstruction(),
                    List.of(new AnthropicMessage("user", request.userContent()))));
            final HttpRequest providerRequest = request(
                    connection, apiKey, body, request.requestTimeoutMs());
            final HttpResponse<String> response = httpClient.send(
                    providerRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiProviderResponseException(
                        "ANTHROPIC_MESSAGES_HTTP_" + response.statusCode(),
                        "AI 服务文本生成请求被拒绝",
                        response.statusCode() == 429 || response.statusCode() >= 500);
            }
            final AnthropicMessageResponse provider = objectMapper.readValue(
                    response.body(), AnthropicMessageResponse.class);
            final String text = provider.content() == null ? null : provider.content().stream()
                    .filter(block -> "text".equals(block.type()))
                    .map(block -> block.text() == null ? "" : block.text())
                    .reduce("", String::concat);
            if (provider.id() == null || text == null || text.isBlank()) {
                throw new AiProviderResponseException(
                        "ANTHROPIC_RESPONSE_INVALID",
                        "AI 服务文本生成响应缺少结果正文", false);
            }
            final AiProviderUsage usage = provider.usage() == null
                    ? new AiProviderUsage(null, null)
                    : new AiProviderUsage(
                            provider.usage().inputTokens(), provider.usage().outputTokens());
            return new AiTextGenerationResult(
                    provider.id(), text, usage,
                    Math.max(0, Duration.ofNanos(System.nanoTime() - startedNanos).toMillis()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务文本生成被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务文本生成通信或解析失败", exception);
        }
    }

    @Override
    public AiTextGenerationResult generateTextStreaming(
            AiConnectionRecord connection,
            char[] apiKey,
            AiTextGenerationRequest request,
            Consumer<String> chunkConsumer) {
        final long startedNanos = System.nanoTime();
        try {
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", request.modelIdentifier());
            body.put("max_tokens", request.maximumOutputUnits());
            body.put("system", request.systemInstruction());
            body.put("messages", List.of(new AnthropicMessage("user", request.userContent())));
            body.put("stream", true);
            final HttpResponse<Stream<String>> response = httpClient.send(
                    streamRequest(connection, apiKey,
                            objectMapper.writeValueAsString(body), request.requestTimeoutMs()),
                    HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                response.body().close();
                throw providerError(response.statusCode());
            }
            final StringBuilder text = new StringBuilder();
            final String[] requestId = {null};
            final Long[] inputUnits = {null};
            final Long[] outputUnits = {null};
            try (Stream<String> lines = response.body()) {
                lines.forEach(line -> acceptAnthropicStreamLine(
                        line, requestId, inputUnits, outputUnits, text, chunkConsumer));
            }
            if (requestId[0] == null || text.isEmpty()) {
                throw new AiProviderResponseException(
                        "ANTHROPIC_RESPONSE_INVALID",
                        "AI 服务流式响应缺少结果正文", false);
            }
            return new AiTextGenerationResult(
                    requestId[0], text.toString(),
                    new AiProviderUsage(inputUnits[0], outputUnits[0]),
                    Math.max(0, Duration.ofNanos(
                            System.nanoTime() - startedNanos).toMillis()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务流式生成被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务流式生成通信或解析失败", exception);
        }
    }

    private void acceptAnthropicStreamLine(
            String rawLine,
            String[] requestId,
            Long[] inputUnits,
            Long[] outputUnits,
            StringBuilder text,
            Consumer<String> chunkConsumer) {
        if (!rawLine.startsWith("data:")) {
            return;
        }
        final String line = rawLine.substring(5).stripLeading();
        if (line.isBlank() || "[DONE]".equals(line)) {
            return;
        }
        try {
            final JsonNode node = objectMapper.readTree(line);
            final JsonNode message = node.path("message");
            if (message.path("id").isTextual()) {
                requestId[0] = message.path("id").asText();
            }
            final JsonNode messageUsage = message.path("usage");
            if (messageUsage.path("input_tokens").isNumber()) {
                inputUnits[0] = messageUsage.path("input_tokens").longValue();
            }
            final JsonNode usage = node.path("usage");
            if (usage.path("output_tokens").isNumber()) {
                outputUnits[0] = usage.path("output_tokens").longValue();
            }
            final JsonNode chunk = node.path("delta").path("text");
            if (chunk.isTextual() && !chunk.asText().isEmpty()) {
                text.append(chunk.asText());
                chunkConsumer.accept(chunk.asText());
            }
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务流式分片解析失败", exception);
        }
    }

    private AiProviderResponseException providerError(int statusCode) {
        return new AiProviderResponseException(
                "ANTHROPIC_MESSAGES_HTTP_" + statusCode,
                "AI 服务文本生成请求被拒绝",
                statusCode == 429 || statusCode >= 500);
    }

    private HttpRequest request(
            AiConnectionRecord connection,
            char[] apiKey,
            String body,
            int requestTimeoutMs) {
        return HttpRequest.newBuilder(URI.create(connection.baseUri()).resolve("messages"))
                .timeout(Duration.ofMillis(Math.min(
                        connection.requestTimeoutMs(), requestTimeoutMs)))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("x-api-key", new String(apiKey))
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    private HttpRequest streamRequest(
            AiConnectionRecord connection,
            char[] apiKey,
            String body,
            int requestTimeoutMs) {
        return HttpRequest.newBuilder(URI.create(connection.baseUri()).resolve("messages"))
                .timeout(Duration.ofMillis(Math.min(
                        connection.requestTimeoutMs(), requestTimeoutMs)))
                .header("Accept", "text/event-stream")
                .header("Content-Type", "application/json")
                .header("x-api-key", new String(apiKey))
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }
}
