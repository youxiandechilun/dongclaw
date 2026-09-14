package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.order.ProviderPaymentIntent;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatNativeOrderRequest;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatNativeOrderResponse;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatPaymentAmount;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatRefundAmount;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatRefundRequest;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatRefundResponse;
import com.dongclaw.backend.module.payment.provider.support.PaymentProtocolSupport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

@Component
public class WechatPayClient {

    private static final URI CERTIFICATE_ENDPOINT = URI.create("https://api.mch.weixin.qq.com/v3/certificates");
    private static final URI NATIVE_ORDER_ENDPOINT =
            URI.create("https://api.mch.weixin.qq.com/v3/pay/transactions/native");
    private static final URI REFUND_ENDPOINT =
            URI.create("https://api.mch.weixin.qq.com/v3/refund/domestic/refunds");
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public WechatPayClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    WechatPayClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public PaymentValidationResult validate(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            char[] apiV3Key) {
        if (apiV3Key.length != 32) {
            return new PaymentValidationResult(false, "WECHAT_API_V3_KEY_INVALID", "微信支付 API v3 密钥必须为 32 个字符");
        }
        final PrivateKey privateKey = PaymentKeySupport.privateKey(privateKeyValue);
        final String path = CERTIFICATE_ENDPOINT.getRawPath();
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String authorization = authorization(
                configuration.merchantId(),
                configuration.merchantSerialNumber(),
                "GET",
                path,
                "",
                timestamp,
                nonce,
                privateKey);
        final HttpRequest request = HttpRequest.newBuilder(CERTIFICATE_ENDPOINT)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("Authorization", authorization)
                .GET()
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return new PaymentValidationResult(
                        false,
                        "WECHAT_HTTP_" + response.statusCode(),
                        "微信支付拒绝配置校验请求");
            }
            if (!verifyResponse(response, configuration.providerPublicKey())) {
                return new PaymentValidationResult(false, "WECHAT_RESPONSE_SIGNATURE_INVALID", "微信支付响应签名校验失败");
            }
            return new PaymentValidationResult(true, "WECHAT_VALIDATED", "微信支付商户签名、平台证书和连通性校验通过");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付配置校验被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付连接或响应读取失败", exception);
        }
    }

    public ProviderPaymentIntent createNativeOrder(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String description,
            long amountFen,
            OffsetDateTime expiresAt) {
        final WechatNativeOrderRequest providerRequest = new WechatNativeOrderRequest(
                configuration.appId(), configuration.merchantId(), description, orderNumber,
                expiresAt.toString(), configuration.notifyUri(),
                new WechatPaymentAmount(amountFen, "CNY"));
        final String body;
        try {
            body = objectMapper.writeValueAsString(providerRequest);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("微信支付预下单请求序列化失败", exception);
        }
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String authorization = authorization(
                configuration.merchantId(), configuration.merchantSerialNumber(), "POST",
                NATIVE_ORDER_ENDPOINT.getRawPath(), body, timestamp, nonce,
                PaymentKeySupport.privateKey(privateKeyValue));
        final HttpRequest request = HttpRequest.newBuilder(NATIVE_ORDER_ENDPOINT)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", authorization)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return failedIntent("WECHAT_HTTP_" + response.statusCode(), "微信支付拒绝预下单请求");
            }
            if (!verifyResponse(response, configuration.providerPublicKey())) {
                return failedIntent("WECHAT_RESPONSE_SIGNATURE_INVALID", "微信支付预下单响应验签失败");
            }
            final WechatNativeOrderResponse provider = objectMapper.readValue(
                    response.body(), WechatNativeOrderResponse.class);
            if (provider.codeUrl() == null || provider.codeUrl().isBlank()) {
                return failedIntent("WECHAT_CODE_URL_MISSING", "微信支付未返回二维码内容");
            }
            return new ProviderPaymentIntent(
                    true, orderNumber, provider.codeUrl(), expiresAt,
                    "WECHAT_ORDER_ACCEPTED", "微信支付已受理预下单请求");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付预下单被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付预下单连接或响应解析失败", exception);
        }
    }

    public ProviderRefundResult refund(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String refundNumber,
            String reason,
            long amountFen) {
        final String body;
        try {
            body = objectMapper.writeValueAsString(new WechatRefundRequest(
                    orderNumber, refundNumber, reason, null,
                    new WechatRefundAmount(amountFen, amountFen, "CNY")));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("微信支付退款请求序列化失败", exception);
        }
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String authorization = authorization(
                configuration.merchantId(), configuration.merchantSerialNumber(), "POST",
                REFUND_ENDPOINT.getRawPath(), body, timestamp, nonce,
                PaymentKeySupport.privateKey(privateKeyValue));
        final HttpRequest request = HttpRequest.newBuilder(REFUND_ENDPOINT)
                .timeout(REQUEST_TIMEOUT).header("Accept", "application/json")
                .header("Content-Type", "application/json").header("Authorization", authorization)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return failedRefund("WECHAT_HTTP_" + response.statusCode(), "微信支付拒绝退款请求");
            }
            if (!verifyResponse(response, configuration.providerPublicKey())) {
                return failedRefund("WECHAT_RESPONSE_SIGNATURE_INVALID", "微信支付退款响应验签失败");
            }
            final WechatRefundResponse provider = objectMapper.readValue(
                    response.body(), WechatRefundResponse.class);
            if (provider.refundId() == null
                    || (!"SUCCESS".equals(provider.status()) && !"PROCESSING".equals(provider.status()))) {
                return failedRefund("WECHAT_REFUND_REJECTED", "微信支付未受理退款请求");
            }
            return new ProviderRefundResult(
                    true, "SUCCESS".equals(provider.status()), provider.refundId(),
                    "WECHAT_REFUND_" + provider.status(), "微信支付已受理退款请求");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付退款被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付退款连接或响应解析失败", exception);
        }
    }

    String authorization(
            String merchantId,
            String serialNumber,
            String method,
            String path,
            String body,
            long timestamp,
            String nonce,
            PrivateKey privateKey) {
        final String message = method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + body + "\n";
        final String signature = PaymentProtocolSupport.sign(message, privateKey);
        return "WECHATPAY2-SHA256-RSA2048 mchid=\"" + merchantId
                + "\",nonce_str=\"" + nonce
                + "\",timestamp=\"" + timestamp
                + "\",serial_no=\"" + serialNumber
                + "\",signature=\"" + signature + "\"";
    }

    private boolean verifyResponse(HttpResponse<String> response, String publicKeyPem) {
        return PaymentProtocolSupport.verifyWechat(
                response, PaymentKeySupport.publicKey(publicKeyPem));
    }

    private ProviderPaymentIntent failedIntent(String code, String message) {
        return new ProviderPaymentIntent(false, null, null, null, code, message);
    }

    private ProviderRefundResult failedRefund(String code, String message) {
        return new ProviderRefundResult(false, false, null, code, message);
    }
}
