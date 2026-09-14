package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiImageUnderstandingRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.openai.OpenAiChatResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class OpenAiMediaCompatibleClient {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    OpenAiMediaCompatibleClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    AiTextGenerationResult understandImages(
            AiConnectionRecord connection, char[] apiKey,
            AiImageUnderstandingRequest request) {
        final long startedNanos = System.nanoTime();
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final List<Map<String, Object>> content = new ArrayList<>();
            content.add(Map.of("type", "text", "text", request.prompt()));
            request.imageDataUrls().forEach(url -> content.add(Map.of(
                    "type", "image_url", "image_url", Map.of("url", url))));
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", request.modelIdentifier());
            body.put("messages", List.of(Map.of("role", "user", "content", content)));
            body.put("max_tokens", request.maximumOutputUnits());
            body.put("temperature", 0);
            final HttpResponse<String> response = send(
                    connection, "chat/completions", authorization,
                    objectMapper.writeValueAsString(body), request.requestTimeoutMs());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerError("OPENAI_VISION_HTTP_" + response.statusCode(),
                        "AI 服务图片理解请求被拒绝", response.statusCode());
            }
            final OpenAiChatResponse provider = objectMapper.readValue(
                    response.body(), OpenAiChatResponse.class);
            if (provider.id() == null || provider.choices() == null
                    || provider.choices().isEmpty()
                    || provider.choices().getFirst().message() == null
                    || provider.choices().getFirst().message().content() == null
                    || provider.choices().getFirst().message().content().isBlank()) {
                throw new AiProviderResponseException(
                        "OPENAI_VISION_RESPONSE_INVALID",
                        "图片理解响应缺少识别正文", false);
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
            throw new AiProviderCommunicationException("图片理解请求被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("图片理解通信或解析失败", exception);
        }
    }

    AiMediaGenerationResult generateImage(
            AiConnectionRecord connection, char[] apiKey,
            AiMediaGenerationRequest request) {
        final long startedNanos = System.nanoTime();
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", request.modelIdentifier());
            body.put("prompt", request.prompt());
            body.put("output_format", "jpeg");
            body.put("response_format", "url");
            body.put("watermark", false);
            if (!request.referenceImageDataUrls().isEmpty()) {
                body.put("image", request.referenceImageDataUrls().size() == 1
                        ? request.referenceImageDataUrls().getFirst()
                        : request.referenceImageDataUrls());
            }
            final HttpResponse<String> response = send(
                    connection, "images/generations", authorization,
                    objectMapper.writeValueAsString(body), request.requestTimeoutMs());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerError("OPENAI_IMAGE_GENERATION_HTTP_" + response.statusCode(),
                        "AI 服务图片生成请求被拒绝", response.statusCode());
            }
            final JsonNode result = objectMapper.readTree(response.body());
            final JsonNode first = result.path("data").path(0);
            String mediaUrl = first.path("url").asText();
            if (mediaUrl.isBlank() && !first.path("b64_json").asText().isBlank()) {
                mediaUrl = "data:image/png;base64," + first.path("b64_json").asText();
            }
            if (mediaUrl.isBlank()) {
                throw new AiProviderResponseException(
                        "OPENAI_IMAGE_GENERATION_RESPONSE_INVALID",
                        "图片生成响应缺少图片结果", false);
            }
            return new AiMediaGenerationResult(
                    result.path("id").asText(null), mediaUrl, "image", null,
                    elapsedMillis(startedNanos));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("图片生成请求被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("图片生成通信或解析失败", exception);
        }
    }

    AiMediaGenerationResult generateVideo(
            AiConnectionRecord connection, char[] apiKey,
            AiMediaGenerationRequest request) {
        final long startedNanos = System.nanoTime();
        final String authorization = "Bearer " + new String(apiKey);
        try {
            final List<Map<String, Object>> content = new ArrayList<>();
            content.add(Map.of("type", "text", "text", request.prompt()));
            request.referenceImageDataUrls().forEach(url -> content.add(Map.of(
                    "type", "image_url", "image_url", Map.of("url", url),
                    "role", "reference_image")));
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", request.modelIdentifier());
            body.put("content", content);
            body.put("duration", request.durationSeconds());
            body.put("ratio", "16:9");
            body.put("generate_audio", true);
            body.put("watermark", false);
            body.put("output_format", "mp4");
            final HttpResponse<String> created = send(
                    connection, "contents/generations/tasks", authorization,
                    objectMapper.writeValueAsString(body),
                    request.requestTimeoutMs());
            if (created.statusCode() < 200 || created.statusCode() >= 300) {
                throw providerError("OPENAI_VIDEO_GENERATION_HTTP_" + created.statusCode(),
                        "AI 服务视频生成任务创建失败", created.statusCode());
            }
            final String taskId = objectMapper.readTree(created.body()).path("id").asText();
            if (taskId.isBlank()) {
                throw new AiProviderResponseException(
                        "OPENAI_VIDEO_GENERATION_RESPONSE_INVALID",
                        "视频生成响应缺少任务编号", false);
            }
            return awaitVideo(connection, authorization, taskId,
                    request.durationSeconds(), request.requestTimeoutMs(), startedNanos);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("视频生成请求被中断", exception);
        } catch (AiProviderResponseException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("视频生成通信或解析失败", exception);
        }
    }

    AiValidationResult validateVideoTaskCreation(
            AiConnectionRecord connection, char[] apiKey, String modelIdentifier) {
        try {
            final String authorization = "Bearer " + new String(apiKey);
            final Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", modelIdentifier);
            body.put("content", List.of(Map.of(
                    "type", "text", "text", "白色背景中的红色小球轻微向右移动")));
            body.put("duration", 5);
            body.put("ratio", "16:9");
            body.put("generate_audio", true);
            body.put("watermark", false);
            body.put("output_format", "mp4");
            final HttpResponse<String> response = send(
                    connection, "contents/generations/tasks", authorization,
                    objectMapper.writeValueAsString(body), connection.requestTimeoutMs());
            final String taskId = response.statusCode() >= 200 && response.statusCode() < 300
                    ? objectMapper.readTree(response.body()).path("id").asText() : "";
            return taskId.isBlank()
                    ? new AiValidationResult(false,
                    "OPENAI_VIDEO_GENERATION_HTTP_" + response.statusCode(),
                    "视频生成任务创建请求被拒绝或响应无效")
                    : new AiValidationResult(true, "OPENAI_VIDEO_TASK_VALIDATED",
                    "视频生成任务已被真实端点接受");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("视频生成校验被中断", exception);
        } catch (IOException exception) {
            throw new AiProviderCommunicationException("视频生成校验通信或解析失败", exception);
        }
    }

    private AiMediaGenerationResult awaitVideo(
            AiConnectionRecord connection, String authorization, String taskId,
            int durationSeconds, int timeoutMs, long startedNanos)
            throws IOException, InterruptedException {
        final long deadline = System.nanoTime() + Duration.ofMillis(timeoutMs).toNanos();
        while (System.nanoTime() < deadline) {
            final HttpResponse<String> response = send(
                    connection, "contents/generations/tasks/" + taskId,
                    authorization, null, timeoutMs);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerError("OPENAI_VIDEO_STATUS_HTTP_" + response.statusCode(),
                        "视频生成状态查询失败", response.statusCode());
            }
            final JsonNode result = objectMapper.readTree(response.body());
            final String status = result.path("status").asText().toLowerCase();
            if (List.of("succeeded", "success", "completed").contains(status)) {
                final String mediaUrl = findMediaUrl(result);
                if (mediaUrl == null) {
                    throw new AiProviderResponseException(
                            "OPENAI_VIDEO_RESULT_MISSING",
                            "视频任务完成但没有返回视频地址", false);
                }
                return new AiMediaGenerationResult(
                        taskId, mediaUrl, "video", durationSeconds,
                        elapsedMillis(startedNanos));
            }
            if (List.of("failed", "cancelled", "canceled").contains(status)) {
                throw new AiProviderResponseException(
                        "OPENAI_VIDEO_GENERATION_FAILED", "上游视频生成任务失败", false);
            }
            Thread.sleep(2_000);
        }
        throw new AiProviderResponseException(
                "OPENAI_VIDEO_GENERATION_TIMEOUT", "视频生成等待超时", true);
    }

    private String findMediaUrl(JsonNode node) {
        if (node == null || node.isMissingNode()) return null;
        if (node.isObject()) {
            for (String field : List.of("video_url", "url", "download_url")) {
                final String value = node.path(field).asText();
                if (value.startsWith("https://")) return value;
            }
            final var fields = node.properties().iterator();
            while (fields.hasNext()) {
                final String nested = findMediaUrl(fields.next().getValue());
                if (nested != null) return nested;
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                final String nested = findMediaUrl(child);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private HttpResponse<String> send(
            AiConnectionRecord connection, String path, String authorization,
            String body, int timeoutMs) throws IOException, InterruptedException {
        final HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(connection.baseUri()).resolve(path))
                .timeout(Duration.ofMillis(Math.min(
                        connection.requestTimeoutMs(), timeoutMs)))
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
