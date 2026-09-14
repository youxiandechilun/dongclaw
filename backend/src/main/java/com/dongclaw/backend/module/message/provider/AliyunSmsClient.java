package com.dongclaw.backend.module.message.provider;

import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.provider.model.AliyunParameter;
import com.dongclaw.backend.module.message.provider.model.AliyunSignResponse;
import com.dongclaw.backend.module.message.provider.model.AliyunSmsResponse;
import com.dongclaw.backend.module.message.provider.model.AliyunTemplateResponse;
import com.dongclaw.backend.module.message.provider.model.AliyunVerificationParameters;
import com.dongclaw.backend.module.message.provider.model.ProviderReviewResult;
import com.dongclaw.backend.module.message.provider.model.ProviderSendResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Component
public class AliyunSmsClient {

    private static final URI ENDPOINT = URI.create("https://dysmsapi.aliyuncs.com/");
    private static final String API_VERSION = "2017-05-25";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);
    private static final DateTimeFormatter ALIYUN_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public AliyunSmsClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build());
    }

    AliyunSmsClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public ProviderReviewResult querySign(String accessKeyId, char[] secret, String signature) {
        final AliyunSignResponse response = execute(
                "QuerySmsSign",
                accessKeyId,
                secret,
                List.of(new AliyunParameter("SignName", signature)),
                AliyunSignResponse.class);
        if (!response.requestSucceeded()) {
            return new ProviderReviewResult(
                    MessageTemplateReviewStatus.ERROR,
                    safeCode(response.code()),
                    safeProviderMessage(response.message()));
        }
        return new ProviderReviewResult(
                reviewStatus(response.signStatus()),
                Integer.toString(response.signStatus() == null ? -1 : response.signStatus()),
                reviewMessage(response.signStatus(), "短信签名"));
    }

    public ProviderReviewResult queryTemplate(String accessKeyId, char[] secret, String templateCode) {
        final AliyunTemplateResponse response = execute(
                "QuerySmsTemplate",
                accessKeyId,
                secret,
                List.of(new AliyunParameter("TemplateCode", templateCode)),
                AliyunTemplateResponse.class);
        if (!response.requestSucceeded()) {
            return new ProviderReviewResult(
                    MessageTemplateReviewStatus.ERROR,
                    safeCode(response.code()),
                    safeProviderMessage(response.message()));
        }
        return new ProviderReviewResult(
                reviewStatus(response.templateStatus()),
                Integer.toString(response.templateStatus() == null ? -1 : response.templateStatus()),
                reviewMessage(response.templateStatus(), "短信模板"));
    }

    public ProviderSendResult sendVerificationCode(
            String accessKeyId,
            char[] secret,
            String phoneNumber,
            String signature,
            String templateCode,
            String verificationCode) {
        final String parameters = writeParameters(verificationCode);
        final AliyunSmsResponse response = execute(
                "SendSms",
                accessKeyId,
                secret,
                List.of(
                        new AliyunParameter("PhoneNumbers", phoneNumber),
                        new AliyunParameter("SignName", signature),
                        new AliyunParameter("TemplateCode", templateCode),
                        new AliyunParameter("TemplateParam", parameters)),
                AliyunSmsResponse.class);
        return new ProviderSendResult(
                response.accepted(),
                response.requestId(),
                response.bizId(),
                safeCode(response.code()),
                safeProviderMessage(response.message()));
    }

    <T> T execute(
            String action,
            String accessKeyId,
            char[] secret,
            List<AliyunParameter> businessParameters,
            Class<T> responseType) {
        final List<AliyunParameter> parameters = commonParameters(action, accessKeyId);
        parameters.addAll(businessParameters);
        parameters.sort(Comparator.comparing(AliyunParameter::name));
        final String canonicalQuery = encodeParameters(parameters);
        final String signature = sign("POST&%2F&" + percentEncode(canonicalQuery), secret);
        parameters.add(new AliyunParameter("Signature", signature));
        final HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(encodeParameters(parameters)))
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new MessageProviderCommunicationException("短信供应商返回非成功 HTTP 状态");
            }
            return objectMapper.readValue(response.body(), responseType);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new MessageProviderCommunicationException("短信供应商请求被中断", exception);
        } catch (IOException exception) {
            throw new MessageProviderCommunicationException("短信供应商连接或响应解析失败", exception);
        }
    }

    private List<AliyunParameter> commonParameters(String action, String accessKeyId) {
        final List<AliyunParameter> parameters = new ArrayList<>();
        parameters.add(new AliyunParameter("AccessKeyId", accessKeyId));
        parameters.add(new AliyunParameter("Action", action));
        parameters.add(new AliyunParameter("Format", "JSON"));
        parameters.add(new AliyunParameter("SignatureMethod", "HMAC-SHA1"));
        parameters.add(new AliyunParameter("SignatureNonce", UUID.randomUUID().toString()));
        parameters.add(new AliyunParameter("SignatureVersion", "1.0"));
        parameters.add(new AliyunParameter(
                "Timestamp",
                ALIYUN_TIMESTAMP_FORMAT.format(Instant.now())));
        parameters.add(new AliyunParameter("Version", API_VERSION));
        return parameters;
    }

    private String encodeParameters(List<AliyunParameter> parameters) {
        return parameters.stream()
                .sorted(Comparator.comparing(AliyunParameter::name))
                .map(parameter -> percentEncode(parameter.name()) + "=" + percentEncode(parameter.value()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    String sign(String value, char[] secret) {
        final byte[] secretBytes = utf8(secret);
        final byte[] key = Arrays.copyOf(secretBytes, secretBytes.length + 1);
        key[key.length - 1] = '&';
        Arrays.fill(secretBytes, (byte) 0);
        try {
            final Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            return Base64.getEncoder().encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("短信供应商请求签名算法不可用", exception);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private byte[] utf8(char[] value) {
        final ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(value));
        final byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }

    String percentEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }

    private String writeParameters(String verificationCode) {
        try {
            return objectMapper.writeValueAsString(new AliyunVerificationParameters(verificationCode));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("验证码模板参数序列化失败", exception);
        }
    }

    private MessageTemplateReviewStatus reviewStatus(Integer providerStatus) {
        if (providerStatus == null) {
            return MessageTemplateReviewStatus.ERROR;
        }
        return switch (providerStatus) {
            case 1 -> MessageTemplateReviewStatus.PENDING;
            case 2 -> MessageTemplateReviewStatus.APPROVED;
            case 3 -> MessageTemplateReviewStatus.REJECTED;
            default -> MessageTemplateReviewStatus.ERROR;
        };
    }

    private String reviewMessage(Integer status, String subject) {
        return switch (status == null ? -1 : status) {
            case 1 -> subject + "仍在供应商审核中";
            case 2 -> subject + "已通过供应商审核";
            case 3 -> subject + "未通过供应商审核";
            default -> subject + "返回了未知审核状态";
        };
    }

    private String safeCode(String code) {
        return code == null || code.isBlank() ? "PROVIDER_RESPONSE_CODE_MISSING" : limit(code, 128);
    }

    private String safeProviderMessage(String message) {
        if (message == null || message.isBlank()) {
            return "供应商未返回结果说明";
        }
        return "OK".equalsIgnoreCase(message)
                ? "供应商已受理请求"
                : "供应商拒绝或无法处理请求，具体原因见供应商结果码";
    }

    private String limit(String value, int maximumLength) {
        return value.length() <= maximumLength ? value : value.substring(0, maximumLength);
    }
}
