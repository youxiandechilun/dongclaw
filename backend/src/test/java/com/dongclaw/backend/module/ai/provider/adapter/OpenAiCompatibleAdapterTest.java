package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
import com.dongclaw.backend.module.ai.provider.model.AiImageUnderstandingRequest;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiCompatibleAdapterTest {

    private static final String API_KEY = "test-openai-key";

    private HttpServer server;
    private final List<CapturedRequest> requests = new ArrayList<>();

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldValidateCatalogAndMinimumTextGeneration() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            if ("/v1/models".equals(exchange.getRequestURI().getPath())) {
                respond(exchange, 200, "{\"data\":[{\"id\":\"model-a\"}]}");
                return;
            }
            respond(exchange, 200,
                    "{\"id\":\"chat-1\",\"choices\":[{\"index\":0,\"message\":{" +
                            "\"role\":\"assistant\",\"content\":\"OK\"}}]}");
        });

        final AiValidationResult result = adapter().validate(
                connection(), API_KEY.toCharArray(), "model-a");

        assertTrue(result.valid());
        assertEquals("OPENAI_COMPATIBLE_VALIDATED", result.code());
        assertEquals(2, requests.size());
        assertEquals("GET", requests.get(0).method());
        assertEquals("/v1/models", requests.get(0).path());
        assertEquals("Bearer " + API_KEY, requests.get(0).authorization());
        assertEquals("POST", requests.get(1).method());
        assertEquals("/v1/chat/completions", requests.get(1).path());
        assertEquals("application/json", requests.get(1).contentType());
        assertTrue(requests.get(1).body().contains("\"model\":\"model-a\""));
        assertTrue(requests.get(1).body().contains("Reply with OK."));
    }

    @Test
    void shouldGenerateTextAndReturnVerifiedUsage() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "{\"id\":\"chat-generation-1\",\"choices\":[{\"index\":0,"
                            + "\"message\":{\"role\":\"assistant\",\"content\":\"整理完成\"}}],"
                            + "\"usage\":{\"prompt_tokens\":23,\"completion_tokens\":7}}" );
        });

        final var result = adapter().generateText(
                connection(), API_KEY.toCharArray(),
                new AiTextGenerationRequest(
                        "model-a", "只处理材料整理。", "整理季度材料", 128, 5_000));

        assertEquals("chat-generation-1", result.providerRequestId());
        assertEquals("整理完成", result.text());
        assertEquals(23L, result.usage().inputUnits());
        assertEquals(7L, result.usage().outputUnits());
        assertTrue(requests.getFirst().body().contains("只处理材料整理。"));
        assertTrue(requests.getFirst().body().contains("整理季度材料"));
        assertTrue(requests.getFirst().body().contains("\"max_tokens\":128"));
    }

    @Test
    void shouldStreamTextChunksAndReturnFinalUsage() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "data: {\"id\":\"chat-stream-1\",\"choices\":[{\"delta\":{\"content\":\"整理\"}}]}\n\n"
                            + "data: {\"id\":\"chat-stream-1\",\"choices\":[{\"delta\":{\"content\":\"完成\"}}]}\n\n"
                            + "data: {\"id\":\"chat-stream-1\",\"choices\":[],\"usage\":{\"prompt_tokens\":25,\"completion_tokens\":8}}\n\n"
                            + "data: [DONE]\n\n");
        });
        final List<String> chunks = new ArrayList<>();

        final var result = adapter().generateTextStreaming(
                connection(), API_KEY.toCharArray(),
                new AiTextGenerationRequest(
                        "model-a", "只处理材料整理。", "整理季度材料", 128, 5_000),
                chunks::add);

        assertEquals(List.of("整理", "完成"), chunks);
        assertEquals("整理完成", result.text());
        assertEquals(25L, result.usage().inputUnits());
        assertEquals(8L, result.usage().outputUnits());
        assertTrue(requests.getFirst().body().contains("\"stream\":true"));
    }

    @Test
    void shouldUnderstandImagesWithoutPassingThemToTextOnlyPayload() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "{\"id\":\"vision-1\",\"choices\":[{\"index\":0,"
                            + "\"message\":{\"role\":\"assistant\","
                            + "\"content\":\"红色方块\"}}],"
                            + "\"usage\":{\"prompt_tokens\":30,\"completion_tokens\":4}}");
        });

        final var result = adapter().understandImages(
                connection(), API_KEY.toCharArray(), new AiImageUnderstandingRequest(
                        "vision-model", "识别图片", List.of(
                        "data:image/png;base64,iVBORw0KGgo="), 128, 5_000));

        assertEquals("红色方块", result.text());
        assertTrue(requests.getFirst().body().contains("\"type\":\"image_url\""));
        assertTrue(requests.getFirst().body().contains("data:image/png;base64"));
    }

    @Test
    void shouldGenerateImageWithReferenceImage() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "{\"id\":\"image-1\",\"data\":[{\"url\":"
                            + "\"https://cdn.example.test/result.png\"}]}");
        });

        final var result = adapter().generateImage(
                connection(), API_KEY.toCharArray(), new AiMediaGenerationRequest(
                        "image-model", "生成海报", List.of(
                        "data:image/png;base64,iVBORw0KGgo="), 0, 5_000));

        assertEquals("https://cdn.example.test/result.png", result.mediaUrl());
        assertTrue(requests.getFirst().body().contains("\"image\":"));
        assertTrue(requests.getFirst().body().contains(
                "\"image\":\"data:image/png;base64,iVBORw0KGgo=\""));
        assertTrue(requests.getFirst().body().contains("\"output_format\":\"jpeg\""));
        assertTrue(requests.getFirst().body().contains("\"response_format\":\"url\""));
    }

    @Test
    void shouldCreatePollAndReturnVideoResult() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            if ("POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 200, "{\"id\":\"video-task-1\"}");
                return;
            }
            respond(exchange, 200, "{\"id\":\"video-task-1\","
                    + "\"status\":\"succeeded\",\"content\":{\"video_url\":"
                    + "\"https://cdn.example.test/result.mp4\"}}");
        });

        final var result = adapter().generateVideo(
                connection(), API_KEY.toCharArray(), new AiMediaGenerationRequest(
                        "video-model", "小球移动", List.of(
                        "data:image/png;base64,iVBORw0KGgo="), 5, 5_000));

        assertEquals("https://cdn.example.test/result.mp4", result.mediaUrl());
        assertEquals(List.of("POST", "GET"), requests.stream()
                .map(CapturedRequest::method).toList());
        final String requestBody = requests.getFirst().body();
        assertTrue(requestBody.contains("\"duration\":5"));
        assertTrue(requestBody.contains("\"ratio\":\"16:9\""));
        assertTrue(requestBody.contains("\"output_format\":\"mp4\""));
        assertTrue(requestBody.contains(
                "\"url\":\"data:image/png;base64,iVBORw0KGgo=\""));
        assertTrue(requestBody.contains("\"role\":\"reference_image\""));
        assertFalse(requestBody.contains("--duration"));
    }

    @Test
    void shouldRejectModelMissingFromCatalog() throws Exception {
        startServer(exchange -> respond(exchange, 200,
                "{\"data\":[{\"id\":\"another-model\"}]}"));

        final AiValidationResult result = adapter().validate(
                connection(), API_KEY.toCharArray(), "model-a");

        assertFalse(result.valid());
        assertEquals("OPENAI_VALIDATION_MODEL_NOT_FOUND", result.code());
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403})
    void shouldReportAuthenticationOrAuthorizationRejection(int status) throws Exception {
        startServer(exchange -> respond(exchange, status, "{\"error\":\"rejected\"}"));

        final AiValidationResult result = adapter().validate(
                connection(), API_KEY.toCharArray(), "model-a");

        assertFalse(result.valid());
        assertEquals("OPENAI_MODELS_HTTP_" + status, result.code());
    }

    @Test
    void shouldRejectMalformedProviderJson() throws Exception {
        startServer(exchange -> respond(exchange, 200, "{not-json"));

        assertThrows(AiProviderCommunicationException.class,
                () -> adapter().validate(connection(), API_KEY.toCharArray(), "model-a"));
    }

    private OpenAiCompatibleAdapter adapter() {
        return new OpenAiCompatibleAdapter(new ObjectMapper(), HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1)).build());
    }

    private AiConnectionRecord connection() {
        return new AiConnectionRecord(
                1L, "aicfg_test", 2L, "aiconn_test", "test", "测试连接", 1L,
                AiConfigurationStatus.ACTIVE, AiConnectionProtocol.OPENAI_COMPATIBLE,
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/",
                "cred_test", "model-a", 2_000, 2, null, "CNY",
                null, null, null, null, null, 1L, 0L, null, null);
    }

    private void startServer(ExchangeHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try {
                handler.handle(exchange);
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    private void capture(HttpExchange exchange) throws IOException {
        requests.add(new CapturedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @FunctionalInterface
    private interface ExchangeHandler {
        void handle(HttpExchange exchange) throws IOException;
    }

    private record CapturedRequest(
            String method,
            String path,
            String authorization,
            String contentType,
            String body) {
    }
}
