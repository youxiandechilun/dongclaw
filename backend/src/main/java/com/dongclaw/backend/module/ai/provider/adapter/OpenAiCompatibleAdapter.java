package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiImageUnderstandingRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiProviderModelDescriptor;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.openai.OpenAiChatRequest;
import com.dongclaw.backend.module.ai.provider.model.openai.OpenAiChatResponse;
import com.dongclaw.backend.module.ai.provider.model.openai.OpenAiMessage;
import com.dongclaw.backend.module.ai.provider.model.openai.OpenAiModelCatalogResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Component
public class OpenAiCompatibleAdapter implements AiServiceAdapter {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final OpenAiMediaCompatibleClient mediaClient;

    @Autowired
    public OpenAiCompatibleAdapter(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build());
    }

    OpenAiCompatibleAdapter(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.mediaClient = new OpenAiMediaCompatibleClient(objectMapper, httpClient);
    }

    @Override
    public AiConnectionProtocol protocol() {
        return AiConnectionProtocol.OPENAI_COMPATIBLE;
    }

    @Override
    public List<AiProviderModelDescriptor> discoverModels(
            AiConnectionRecord connection, char[] apiKey) {
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final HttpResponse<String> response = send(
                    connection, "models", authorization, null,
                    connection.requestTimeoutMs());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerError("OPENAI_MODELS_HTTP_" + response.statusCode(),
                        "AI 服务模型目录请求被拒绝", response.statusCode());
            }
            final OpenAiModelCatalogResponse catalog = objectMapper.readValue(
                    response.body(), OpenAiModelCatalogResponse.class);
            if (catalog.data() == null) {
                return List.of();
            }
            return catalog.data().stream()
                    .filter(item -> item.id() != null && !item.id().isBlank())
                    .map(item -> new AiProviderModelDescriptor(item.id(), item.id()))
                    .distinct()
                    .toList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务模型目录请求被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务模型目录通信或解析失败", exception);
        }
    }

    @Override
    public AiValidationResult validate(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final HttpResponse<String> catalogResponse = send(
                    connection, "models", authorization, null,
                    connection.requestTimeoutMs());
            if (catalogResponse.statusCode() != 200) {
                return failed("OPENAI_MODELS_HTTP_" + catalogResponse.statusCode(),
                        "AI 服务模型目录请求被拒绝");
            }
            final OpenAiModelCatalogResponse catalog = objectMapper.readValue(
                    catalogResponse.body(), OpenAiModelCatalogResponse.class);
            if (catalog.data() == null || catalog.data().stream()
                    .noneMatch(model -> modelIdentifier.equals(model.id()))) {
                return failed("OPENAI_VALIDATION_MODEL_NOT_FOUND", "AI 服务未返回校验模型");
            }
            final String body = objectMapper.writeValueAsString(new OpenAiChatRequest(
                    modelIdentifier, List.of(new OpenAiMessage("user", "Reply with OK.")),
                    1, 0));
            final HttpResponse<String> response = send(
                    connection, "chat/completions", authorization, body,
                    connection.requestTimeoutMs());
            if (response.statusCode() != 200) {
                return failed("OPENAI_GENERATION_HTTP_" + response.statusCode(),
                        "AI 服务最小文本能力请求被拒绝");
            }
            final OpenAiChatResponse generation = objectMapper.readValue(
                    response.body(), OpenAiChatResponse.class);
            if (generation.id() == null || generation.choices() == null
                    || generation.choices().isEmpty()) {
                return failed("OPENAI_GENERATION_RESPONSE_INVALID",
                        "AI 服务最小文本能力响应无效");
            }
            return new AiValidationResult(true, "OPENAI_COMPATIBLE_VALIDATED",
                    "AI 服务鉴权、模型目录和最小文本能力校验通过");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务校验被中断", exception);
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务连接或响应解析失败", exception);
        }
    }

    @Override
    public AiTextGenerationResult generateText(
            AiConnectionRecord connection, char[] apiKey,
            AiTextGenerationRequest request) {
        final long startedNanos = System.nanoTime();
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final String body = objectMapper.writeValueAsString(new OpenAiChatRequest(
                    request.modelIdentifier(), List.of(
                    new OpenAiMessage("system", request.systemInstruction()),
                    new OpenAiMessage("user", request.userContent())),
                    request.maximumOutputUnits(), 0));
            final HttpResponse<String> response = send(
                    connection, "chat/completions", authorization, body,
                    request.requestTimeoutMs());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerError("OPENAI_GENERATION_HTTP_" + response.statusCode(),
                        "AI 服务文本生成请求被拒绝", response.statusCode());
            }
            final OpenAiChatResponse provider = objectMapper.readValue(
                    response.body(), OpenAiChatResponse.class);
            if (provider.id() == null || provider.choices() == null
                    || provider.choices().isEmpty()
                    || provider.choices().getFirst().message() == null
                    || provider.choices().getFirst().message().content() == null
                    || provider.choices().getFirst().message().content().isBlank()) {
                throw new AiProviderResponseException(
                        "OPENAI_GENERATION_RESPONSE_INVALID",
                        "AI 服务文本生成响应缺少结果正文", false);
            }
            final AiProviderUsage usage = provider.usage() == null
                    ? new AiProviderUsage(null, null)
                    : new AiProviderUsage(provider.usage().promptTokens(),
                    provider.usage().completionTokens());
            return new AiTextGenerationResult(
                    provider.id(), provider.choices().getFirst().message().content(),
                    usage, elapsedMillis(startedNanos));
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
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", request.modelIdentifier());
            body.put("messages", List.of(
                    new OpenAiMessage("system", request.systemInstruction()),
                    new OpenAiMessage("user", request.userContent())));
            body.put("max_tokens", request.maximumOutputUnits());
            body.put("temperature", 0);
            body.put("stream", true);
            body.put("stream_options", Map.of("include_usage", true));
            if (isVolcengineArk(connection)) {
                body.put("thinking", Map.of("type", "disabled"));
            }
            final HttpResponse<Stream<String>> response = sendStream(
                    connection, "chat/completions", authorization,
                    objectMapper.writeValueAsString(body), request.requestTimeoutMs());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                response.body().close();
                throw providerError("OPENAI_GENERATION_HTTP_" + response.statusCode(),
                        "AI 服务文本生成请求被拒绝", response.statusCode());
            }
            final OpenAiStreamDecoder decoder = new OpenAiStreamDecoder(
                    objectMapper, response.headers().firstValue("x-request-id").orElse(null));
            OpenAiTimedStreamReader.consume(
                    response.body(), line -> decoder.accept(line, chunkConsumer),
                    Math.min(connection.requestTimeoutMs(), request.requestTimeoutMs()));
            final OpenAiStreamDecoder.Decoded decoded = decoder.finish();
            return new AiTextGenerationResult(
                    decoded.requestId(), decoded.text(), decoded.usage(),
                    elapsedMillis(startedNanos));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI 服务流式生成被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("AI 服务流式生成通信或解析失败", exception);
        }
    }

    @Override
    public AiTextGenerationResult understandImages(
            AiConnectionRecord connection, char[] apiKey,
            AiImageUnderstandingRequest request) {
        return mediaClient.understandImages(connection, apiKey, request);
    }

    @Override
    public AiMediaGenerationResult generateImage(
            AiConnectionRecord connection, char[] apiKey,
            AiMediaGenerationRequest request) {
        return mediaClient.generateImage(connection, apiKey, request);
    }

    @Override
    public AiMediaGenerationResult generateVideo(
            AiConnectionRecord connection, char[] apiKey,
            AiMediaGenerationRequest request) {
        return mediaClient.generateVideo(connection, apiKey, request);
    }

    @Override
    public AiValidationResult validateImageUnderstanding(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final List<Map<String, Object>> content = List.of(
                    Map.of("type", "text", "text", "只回答图片中的主要颜色。"),
                    Map.of("type", "image_url", "image_url",
                            Map.of("url", validationImageDataUrl())));
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", modelIdentifier);
            body.put("messages", List.of(Map.of("role", "user", "content", content)));
            body.put("max_tokens", 16);
            body.put("temperature", 0);
            final HttpResponse<String> response = send(
                    connection, "chat/completions", authorization,
                    objectMapper.writeValueAsString(body), connection.requestTimeoutMs());
            final JsonNode result = response.statusCode() == 200
                    ? objectMapper.readTree(response.body()) : null;
            if (result == null || result.path("choices").isEmpty()
                    || result.path("choices").path(0).path("message")
                    .path("content").asText().isBlank()) {
                return failed("OPENAI_VISION_HTTP_" + response.statusCode(),
                        "图片理解最小请求被拒绝或响应无效");
            }
            return new AiValidationResult(true, "OPENAI_IMAGE_UNDERSTANDING_VALIDATED",
                    "图片理解最小请求校验通过");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("图片理解校验被中断", exception);
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("图片理解校验通信或解析失败", exception);
        }
    }

    @Override
    public AiValidationResult validateImageGeneration(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        try {
            final var result = mediaClient.generateImage(
                    connection, apiKey, new AiMediaGenerationRequest(
                            modelIdentifier, "纯白背景中央的一个小红色圆点，极简测试图",
                            List.of(), 0, connection.requestTimeoutMs()));
            return result.mediaUrl().isBlank()
                    ? failed("OPENAI_IMAGE_GENERATION_RESPONSE_INVALID", "图片生成响应缺少图片结果")
                    : new AiValidationResult(true, "OPENAI_IMAGE_GENERATION_VALIDATED",
                    "图片生成最小请求校验通过");
        } catch (AiProviderResponseException exception) {
            return failed(exception.resultCode(), exception.getMessage());
        }
    }

    @Override
    public AiValidationResult validateVideoGeneration(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        return mediaClient.validateVideoTaskCreation(connection, apiKey, modelIdentifier);
    }

    private String validationImageDataUrl() throws IOException {
        final BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        final var graphics = image.createGraphics();
        try {
            graphics.setColor(java.awt.Color.RED);
            graphics.fillRect(0, 0, 64, 64);
        } finally {
            graphics.dispose();
        }
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return "data:image/png;base64,"
                + Base64.getEncoder().encodeToString(output.toByteArray());
    }

    private HttpResponse<String> send(
            AiConnectionRecord connection, String path, String authorization,
            String body, int requestTimeoutMs) throws IOException, InterruptedException {
        final HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(connection.baseUri()).resolve(path))
                .timeout(Duration.ofMillis(Math.min(
                        connection.requestTimeoutMs(), requestTimeoutMs)))
                .header("Accept", "application/json")
                .header("Authorization", authorization);
        final HttpRequest request = body == null
                ? builder.GET().build()
                : builder.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8)).build();
        return httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<Stream<String>> sendStream(
            AiConnectionRecord connection,
            String path,
            String authorization,
            String body,
            int requestTimeoutMs) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(
                        URI.create(connection.baseUri()).resolve(path))
                .timeout(Duration.ofMillis(Math.min(
                        connection.requestTimeoutMs(), requestTimeoutMs)))
                .header("Accept", "text/event-stream")
                .header("Authorization", authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request,
                HttpResponse.BodyHandlers.ofLines());
    }

    private AiValidationResult failed(String code, String message) {
        return new AiValidationResult(false, code, message);
    }

    private boolean isVolcengineArk(AiConnectionRecord connection) {
        final String baseUri = connection.baseUri().toLowerCase();
        return baseUri.contains("ark.cn-beijing.volces.com/api/v3");
    }

    private AiProviderResponseException providerError(
            String code, String message, int statusCode) {
        return new AiProviderResponseException(
                code, message, statusCode == 429 || statusCode >= 500);
    }

    private long elapsedMillis(long startedNanos) {
        return Math.max(0, Duration.ofNanos(
                System.nanoTime() - startedNanos).toMillis());
    }
}
