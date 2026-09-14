package com.dongclaw.backend.module.channel.provider;

import com.dongclaw.backend.module.channel.provider.model.ChannelGatewayRequests;
import com.dongclaw.backend.module.channel.provider.model.ChannelGatewayResponses;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class ChatChannelGatewayClient {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public ChatChannelGatewayClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build());
    }

    ChatChannelGatewayClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public ChannelGatewayResponses.Validation validate(
            String baseUrl, char[] credential, ChannelGatewayRequests.Validation request) {
        return post(baseUrl, "/v1/channel-configurations/validate", credential,
                request, ChannelGatewayResponses.Validation.class);
    }

    public ChannelGatewayResponses.TestMessage testMessage(
            String baseUrl, char[] credential, ChannelGatewayRequests.TestMessage request) {
        return post(baseUrl, "/v1/messages/test", credential,
                request, ChannelGatewayResponses.TestMessage.class);
    }

    private <T> T post(
            String baseUrl, String path, char[] credential,
            java.lang.Record request, Class<T> responseType) {
        try {
            final String body = objectMapper.writeValueAsString(request);
            final HttpRequest httpRequest = HttpRequest.newBuilder(endpoint(baseUrl, path))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + new String(credential))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            final HttpResponse<String> response = httpClient.send(
                    httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ChatChannelGatewayException("渠道接入服务返回非成功状态");
            }
            return objectMapper.readValue(response.body(), responseType);
        } catch (JsonProcessingException exception) {
            throw new ChatChannelGatewayException("渠道接入服务响应格式无效", exception);
        } catch (IOException exception) {
            throw new ChatChannelGatewayException("渠道接入服务连接失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ChatChannelGatewayException("渠道接入服务请求被中断", exception);
        } catch (IllegalArgumentException exception) {
            throw new ChatChannelGatewayException("渠道接入服务地址无效", exception);
        }
    }

    private URI endpoint(String baseUrl, String path) {
        final String normalized = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        return URI.create(normalized + path);
    }
}
