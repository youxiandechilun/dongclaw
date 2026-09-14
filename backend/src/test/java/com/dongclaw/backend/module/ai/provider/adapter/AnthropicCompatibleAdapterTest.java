package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationRequest;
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

class AnthropicCompatibleAdapterTest {

    private static final String API_KEY = "test-anthropic-key";

    private HttpServer server;
    private CapturedRequest request;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldValidateMinimumMessageCapabilityAndProtocolHeaders() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "{\"id\":\"msg-1\",\"type\":\"message\",\"content\":[{" +
                            "\"type\":\"text\",\"text\":\"OK\"}]}");
        });

        final AiValidationResult result = adapter().validate(
                connection(), API_KEY.toCharArray(), "model-a");

        assertTrue(result.valid());
        assertEquals("ANTHROPIC_COMPATIBLE_VALIDATED", result.code());
        assertEquals("POST", request.method());
        assertEquals("/v1/messages", request.path());
        assertEquals(API_KEY, request.apiKey());
        assertEquals("2023-06-01", request.anthropicVersion());
        assertEquals("application/json", request.contentType());
        assertTrue(request.body().contains("\"model\":\"model-a\""));
        assertTrue(request.body().contains("Reply with OK."));
    }

    @Test
    void shouldGenerateTextAndReturnVerifiedUsage() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "{\"id\":\"msg-generation-1\",\"type\":\"message\",\"content\":[{"
                            + "\"type\":\"text\",\"text\":\"整理完成\"}],"
                            + "\"usage\":{\"input_tokens\":19,\"output_tokens\":6}}" );
        });

        final var result = adapter().generateText(
                connection(), API_KEY.toCharArray(),
                new AiTextGenerationRequest(
                        "model-a", "只处理材料整理。", "整理季度材料", 128, 5_000));

        assertEquals("msg-generation-1", result.providerRequestId());
        assertEquals("整理完成", result.text());
        assertEquals(19L, result.usage().inputUnits());
        assertEquals(6L, result.usage().outputUnits());
        assertTrue(request.body().contains("\"system\":\"只处理材料整理。\""));
        assertTrue(request.body().contains("整理季度材料"));
        assertTrue(request.body().contains("\"max_tokens\":128"));
    }

    @Test
    void shouldStreamTextChunksAndReturnFinalUsage() throws Exception {
        startServer(exchange -> {
            capture(exchange);
            respond(exchange, 200,
                    "event: message_start\n"
                            + "data: {\"type\":\"message_start\",\"message\":{\"id\":\"msg-stream-1\",\"usage\":{\"input_tokens\":21}}}\n\n"
                            + "event: content_block_delta\n"
                            + "data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"整理\"}}\n\n"
                            + "event: content_block_delta\n"
                            + "data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"完成\"}}\n\n"
                            + "event: message_delta\n"
                            + "data: {\"type\":\"message_delta\",\"usage\":{\"output_tokens\":7}}\n\n");
        });
        final List<String> chunks = new ArrayList<>();

        final var result = adapter().generateTextStreaming(
                connection(), API_KEY.toCharArray(),
                new AiTextGenerationRequest(
                        "model-a", "只处理材料整理。", "整理季度材料", 128, 5_000),
                chunks::add);

        assertEquals(List.of("整理", "完成"), chunks);
        assertEquals("整理完成", result.text());
        assertEquals(21L, result.usage().inputUnits());
        assertEquals(7L, result.usage().outputUnits());
        assertTrue(request.body().contains("\"stream\":true"));
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403})
    void shouldReportAuthenticationOrAuthorizationRejection(int status) throws Exception {
        startServer(exchange -> respond(exchange, status, "{\"error\":\"rejected\"}"));

        final AiValidationResult result = adapter().validate(
                connection(), API_KEY.toCharArray(), "model-a");

        assertFalse(result.valid());
        assertEquals("ANTHROPIC_MESSAGES_HTTP_" + status, result.code());
    }

    @Test
    void shouldRejectMalformedProviderJson() throws Exception {
        startServer(exchange -> respond(exchange, 200, "{not-json"));

        assertThrows(AiProviderCommunicationException.class,
                () -> adapter().validate(connection(), API_KEY.toCharArray(), "model-a"));
    }

    private AnthropicCompatibleAdapter adapter() {
        return new AnthropicCompatibleAdapter(new ObjectMapper(), HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1)).build());
    }

    private AiConnectionRecord connection() {
        return new AiConnectionRecord(
                1L, "aicfg_test", 2L, "aiconn_test", "test", "测试连接", 1L,
                AiConfigurationStatus.ACTIVE, AiConnectionProtocol.ANTHROPIC_COMPATIBLE,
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
        request = new CapturedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("x-api-key"),
                exchange.getRequestHeaders().getFirst("anthropic-version"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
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
            String apiKey,
            String anthropicVersion,
            String contentType,
            String body) {
    }
}
