package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import com.dongclaw.backend.module.payment.model.order.ProviderPaymentIntent;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradePrecreateEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradePrecreateRequest;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradePrecreateResponse;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryRequest;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryResponse;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayTradeRefundEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayTradeRefundRequest;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayTradeRefundResponse;
import com.dongclaw.backend.module.payment.provider.support.PaymentProtocolSupport;
import com.dongclaw.backend.module.payment.provider.support.PaymentProtocolSupport.AlipayParameter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class AlipayClient {

    private static final URI PRODUCTION_ENDPOINT = URI.create("https://openapi.alipay.com/gateway.do");
    private static final URI SANDBOX_ENDPOINT = URI.create("https://openapi-sandbox.dl.alipaydev.com/gateway.do");
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public AlipayClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    AlipayClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public PaymentValidationResult validate(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue) {
        final PrivateKey privateKey = PaymentKeySupport.privateKey(privateKeyValue);
        final List<AlipayParameter> parameters = queryParameters(configuration);
        final String canonical = PaymentProtocolSupport.canonical(parameters);
        parameters.add(new AlipayParameter("sign", PaymentProtocolSupport.sign(canonical, privateKey)));
        final HttpRequest request = HttpRequest.newBuilder(endpoint(configuration.environment()))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters)))
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return new PaymentValidationResult(
                        false,
                        "ALIPAY_HTTP_" + response.statusCode(),
                        "支付宝拒绝配置校验请求");
            }
            final AlipayTradeQueryEnvelope envelope = objectMapper.readValue(
                    response.body(),
                    AlipayTradeQueryEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !verifyResponse(response.body(), envelope.sign(), configuration.providerPublicKey())) {
                return new PaymentValidationResult(false, "ALIPAY_RESPONSE_SIGNATURE_INVALID", "支付宝响应签名校验失败");
            }
            return validationResult(envelope.response());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝配置校验被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝连接或响应解析失败", exception);
        }
    }

    public ProviderPaymentIntent createNativeOrder(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String description,
            long amountFen,
            OffsetDateTime expiresAt) {
        final AlipayTradePrecreateRequest business = new AlipayTradePrecreateRequest(
                orderNumber,
                BigDecimal.valueOf(amountFen, 2).setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                description,
                "30m");
        final String businessJson;
        try {
            businessJson = objectMapper.writeValueAsString(business);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("支付宝预下单请求序列化失败", exception);
        }
        final List<AlipayParameter> parameters = commonParameters(
                configuration,
                "alipay.trade.precreate",
                businessJson);
        parameters.add(new AlipayParameter(
                "sign",
                PaymentProtocolSupport.sign(
                        PaymentProtocolSupport.canonical(parameters),
                        PaymentKeySupport.privateKey(privateKeyValue))));
        final HttpRequest request = HttpRequest.newBuilder(endpoint(configuration.environment()))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters)))
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return failedIntent("ALIPAY_HTTP_" + response.statusCode(), "支付宝拒绝预下单请求");
            }
            final AlipayTradePrecreateEnvelope envelope = objectMapper.readValue(
                    response.body(), AlipayTradePrecreateEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !verifyResponse(response.body(), envelope.sign(), configuration.providerPublicKey(),
                    "alipay_trade_precreate_response")) {
                return failedIntent("ALIPAY_RESPONSE_SIGNATURE_INVALID", "支付宝预下单响应验签失败");
            }
            final AlipayTradePrecreateResponse provider = envelope.response();
            if (!"10000".equals(provider.code()) || provider.qrCode() == null) {
                return failedIntent(safeCode(provider.subCode()), "支付宝未受理预下单请求");
            }
            return new ProviderPaymentIntent(
                    true, provider.outTradeNumber(), provider.qrCode(), expiresAt,
                    "ALIPAY_ORDER_ACCEPTED", "支付宝已受理预下单请求");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝预下单被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝预下单连接或响应解析失败", exception);
        }
    }

    public ProviderRefundResult refund(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String refundNumber,
            String reason,
            long amountFen) {
        final String businessJson;
        try {
            businessJson = objectMapper.writeValueAsString(new AlipayTradeRefundRequest(
                    orderNumber, BigDecimal.valueOf(amountFen, 2).setScale(2).toPlainString(),
                    reason, refundNumber));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("支付宝退款请求序列化失败", exception);
        }
        final List<AlipayParameter> parameters = commonParameters(
                configuration, "alipay.trade.refund", businessJson);
        parameters.add(new AlipayParameter(
                "sign", PaymentProtocolSupport.sign(
                        PaymentProtocolSupport.canonical(parameters),
                        PaymentKeySupport.privateKey(privateKeyValue))));
        final HttpRequest request = HttpRequest.newBuilder(endpoint(configuration.environment()))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters))).build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return failedRefund("ALIPAY_HTTP_" + response.statusCode(), "支付宝拒绝退款请求");
            }
            final AlipayTradeRefundEnvelope envelope = objectMapper.readValue(
                    response.body(), AlipayTradeRefundEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !verifyResponse(response.body(), envelope.sign(), configuration.providerPublicKey(),
                    "alipay_trade_refund_response")) {
                return failedRefund("ALIPAY_RESPONSE_SIGNATURE_INVALID", "支付宝退款响应验签失败");
            }
            final AlipayTradeRefundResponse provider = envelope.response();
            if (!"10000".equals(provider.code())) {
                return failedRefund(provider.subCode(), "支付宝未受理退款请求");
            }
            return new ProviderRefundResult(
                    true, true, provider.tradeNumber(), "ALIPAY_REFUND_SUCCEEDED", "支付宝退款成功");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝退款被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝退款连接或响应解析失败", exception);
        }
    }

    private List<AlipayParameter> queryParameters(PaymentConfigurationRecord configuration) {
        try {
            return commonParameters(
                    configuration,
                    "alipay.trade.query",
                    objectMapper.writeValueAsString(new AlipayTradeQueryRequest(
                            "DONGCLAW_CONFIG_VALIDATION_" + UUID.randomUUID())));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("支付宝校验请求序列化失败", exception);
        }
    }

    private List<AlipayParameter> commonParameters(
            PaymentConfigurationRecord configuration,
            String method,
            String businessJson) {
        final List<AlipayParameter> parameters = new ArrayList<>();
        parameters.add(new AlipayParameter("app_id", configuration.appId()));
        parameters.add(new AlipayParameter("method", method));
        parameters.add(new AlipayParameter("format", "JSON"));
        parameters.add(new AlipayParameter("charset", "utf-8"));
        parameters.add(new AlipayParameter("sign_type", "RSA2"));
        parameters.add(new AlipayParameter(
                "timestamp",
                TIMESTAMP_FORMAT.format(LocalDateTime.now(BUSINESS_ZONE))));
        parameters.add(new AlipayParameter("version", "1.0"));
        parameters.add(new AlipayParameter("notify_url", configuration.notifyUri()));
        parameters.add(new AlipayParameter("biz_content", businessJson));
        return parameters;
    }

    private PaymentValidationResult validationResult(AlipayTradeQueryResponse response) {
        if ("10000".equals(response.code())
                || "ACQ.TRADE_NOT_EXIST".equals(response.subCode())) {
            return new PaymentValidationResult(true, "ALIPAY_VALIDATED", "支付宝应用签名、公钥和连通性校验通过");
        }
        final String code = response.subCode() == null ? response.code() : response.subCode();
        return new PaymentValidationResult(false, safeCode(code), "支付宝拒绝配置校验请求");
    }

    private boolean verifyResponse(String body, String encodedSignature, String publicKeyPem) {
        return verifyResponse(body, encodedSignature, publicKeyPem, "alipay_trade_query_response");
    }

    private boolean verifyResponse(
            String body,
            String encodedSignature,
            String publicKeyPem,
            String responseKey) {
        return PaymentProtocolSupport.verifyAlipayObject(
                body, encodedSignature, PaymentKeySupport.publicKey(publicKeyPem), responseKey);
    }

    private URI endpoint(PaymentEnvironment environment) {
        return environment == PaymentEnvironment.SANDBOX ? SANDBOX_ENDPOINT : PRODUCTION_ENDPOINT;
    }

    private String safeCode(String code) {
        if (code == null || code.isBlank()) {
            return "ALIPAY_RESULT_CODE_MISSING";
        }
        return code.length() <= 128 ? code : code.substring(0, 128);
    }

    private ProviderPaymentIntent failedIntent(String code, String message) {
        return new ProviderPaymentIntent(false, null, null, null, safeCode(code), message);
    }

    private ProviderRefundResult failedRefund(String code, String message) {
        return new ProviderRefundResult(false, false, null, safeCode(code), message);
    }

}
