package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.ProviderTradeStatus;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundQueryResult;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundState;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryRequest;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryResponse;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayRefundQueryEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayRefundQueryRequest;
import com.dongclaw.backend.module.payment.provider.model.alipay.refund.AlipayRefundQueryResponse;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatTransactionQueryResponse;
import com.dongclaw.backend.module.payment.provider.model.wechat.WechatRefundResponse;
import com.dongclaw.backend.module.payment.provider.support.PaymentProtocolSupport;
import com.dongclaw.backend.module.payment.provider.support.PaymentProtocolSupport.AlipayParameter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class PaymentTradeQueryClient {

    private static final URI ALIPAY_ENDPOINT = URI.create("https://openapi.alipay.com/gateway.do");
    private static final Duration TIMEOUT = Duration.ofSeconds(12);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public PaymentTradeQueryClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    PaymentTradeQueryClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public ProviderTradeStatus query(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        return configuration.channelCode() == PaymentChannelCode.WECHAT_PAY
                ? queryWechat(configuration, privateKeyValue, orderNumber)
                : queryAlipay(configuration, privateKeyValue, orderNumber);
    }

    private ProviderTradeStatus queryWechat(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        final String encodedOrder = URLEncoder.encode(orderNumber, StandardCharsets.UTF_8).replace("+", "%20");
        final String path = "/v3/pay/transactions/out-trade-no/" + encodedOrder;
        final URI endpoint = URI.create("https://api.mch.weixin.qq.com" + path
                + "?mchid=" + URLEncoder.encode(configuration.merchantId(), StandardCharsets.UTF_8));
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String authorization = wechatAuthorization(
                configuration, path + "?mchid=" + configuration.merchantId(), timestamp, nonce,
                PaymentKeySupport.privateKey(privateKeyValue));
        final HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(TIMEOUT)
                .header("Accept", "application/json").header("Authorization", authorization).GET().build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 404) {
                return new ProviderTradeStatus(false, false, 0, null, "WECHAT_TRADE_NOT_FOUND");
            }
            if (response.statusCode() != 200 || !PaymentProtocolSupport.verifyWechat(
                    response, PaymentKeySupport.publicKey(configuration.providerPublicKey()))) {
                throw new PaymentProviderCommunicationException("微信支付订单查询失败或响应验签失败");
            }
            final WechatTransactionQueryResponse provider = objectMapper.readValue(
                    response.body(), WechatTransactionQueryResponse.class);
            final boolean paid = "SUCCESS".equals(provider.tradeState());
            final long amount = provider.amount() == null ? 0 : provider.amount().total();
            return new ProviderTradeStatus(
                    true, paid, amount, provider.transactionId(), "WECHAT_" + provider.tradeState());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付订单查询被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付订单查询连接或解析失败", exception);
        }
    }

    private ProviderTradeStatus queryAlipay(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        try {
            final String business = objectMapper.writeValueAsString(new AlipayTradeQueryRequest(orderNumber));
            final List<AlipayParameter> parameters = PaymentProtocolSupport.alipayParameters(
                    configuration, "alipay.trade.query", business);
            parameters.add(new AlipayParameter(
                    "sign", PaymentProtocolSupport.sign(
                    PaymentProtocolSupport.canonical(parameters), PaymentKeySupport.privateKey(privateKeyValue))));
            final HttpRequest request = HttpRequest.newBuilder(ALIPAY_ENDPOINT).timeout(TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters))).build();
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new PaymentProviderCommunicationException("支付宝订单查询 HTTP 状态异常");
            }
            final AlipayTradeQueryEnvelope envelope = objectMapper.readValue(
                    response.body(), AlipayTradeQueryEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !PaymentProtocolSupport.verifyAlipayObject(
                    response.body(), envelope.sign(), PaymentKeySupport.publicKey(configuration.providerPublicKey()),
                    "alipay_trade_query_response")) {
                throw new PaymentProviderCommunicationException("支付宝订单查询响应验签失败");
            }
            final AlipayTradeQueryResponse provider = envelope.response();
            if ("ACQ.TRADE_NOT_EXIST".equals(provider.subCode())) {
                return new ProviderTradeStatus(false, false, 0, null, "ALIPAY_TRADE_NOT_FOUND");
            }
            if (!"10000".equals(provider.code())) {
                throw new PaymentProviderCommunicationException("支付宝订单查询业务状态异常");
            }
            final long amount = provider.totalAmount() == null
                    ? 0 : new java.math.BigDecimal(provider.totalAmount()).movePointRight(2).longValueExact();
            final boolean paid = "TRADE_SUCCESS".equals(provider.tradeStatus())
                    || "TRADE_FINISHED".equals(provider.tradeStatus());
            return new ProviderTradeStatus(
                    true, paid, amount, provider.tradeNumber(), "ALIPAY_" + provider.tradeStatus());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝订单查询被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝订单查询连接或解析失败", exception);
        }
    }

    public ProviderRefundQueryResult queryRefund(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String refundNumber) {
        return configuration.channelCode() == PaymentChannelCode.WECHAT_PAY
                ? queryWechatRefund(configuration, privateKeyValue, refundNumber)
                : queryAlipayRefund(configuration, privateKeyValue, orderNumber, refundNumber);
    }

    private ProviderRefundQueryResult queryWechatRefund(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String refundNumber) {
        final String encodedRefund = URLEncoder.encode(refundNumber, StandardCharsets.UTF_8).replace("+", "%20");
        final String path = "/v3/refund/domestic/refunds/out-refund-no/" + encodedRefund;
        final URI endpoint = URI.create("https://api.mch.weixin.qq.com" + path);
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String authorization = wechatAuthorization(
                configuration, path, timestamp, nonce, PaymentKeySupport.privateKey(privateKeyValue));
        final HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(TIMEOUT)
                .header("Accept", "application/json").header("Authorization", authorization).GET().build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 404) {
                return new ProviderRefundQueryResult(
                        ProviderRefundState.NOT_FOUND, null, "WECHAT_REFUND_NOT_FOUND");
            }
            if (response.statusCode() != 200 || !PaymentProtocolSupport.verifyWechat(
                    response, PaymentKeySupport.publicKey(configuration.providerPublicKey()))) {
                throw new PaymentProviderCommunicationException("微信支付退款查询失败或响应验签失败");
            }
            final WechatRefundResponse provider = objectMapper.readValue(
                    response.body(), WechatRefundResponse.class);
            return new ProviderRefundQueryResult(
                    wechatRefundState(provider.status()), provider.refundId(),
                    "WECHAT_REFUND_" + safeState(provider.status()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付退款查询被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付退款查询连接或解析失败", exception);
        }
    }

    private ProviderRefundQueryResult queryAlipayRefund(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber,
            String refundNumber) {
        try {
            final String business = objectMapper.writeValueAsString(
                    new AlipayRefundQueryRequest(orderNumber, refundNumber));
            final List<AlipayParameter> parameters = PaymentProtocolSupport.alipayParameters(
                    configuration, "alipay.trade.fastpay.refund.query", business);
            parameters.add(new AlipayParameter(
                    "sign", PaymentProtocolSupport.sign(
                    PaymentProtocolSupport.canonical(parameters), PaymentKeySupport.privateKey(privateKeyValue))));
            final HttpRequest request = HttpRequest.newBuilder(ALIPAY_ENDPOINT).timeout(TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters))).build();
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new PaymentProviderCommunicationException("支付宝退款查询 HTTP 状态异常");
            }
            final AlipayRefundQueryEnvelope envelope = objectMapper.readValue(
                    response.body(), AlipayRefundQueryEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !PaymentProtocolSupport.verifyAlipayObject(
                    response.body(), envelope.sign(), PaymentKeySupport.publicKey(configuration.providerPublicKey()),
                    "alipay_trade_fastpay_refund_query_response")) {
                throw new PaymentProviderCommunicationException("支付宝退款查询响应验签失败");
            }
            final AlipayRefundQueryResponse provider = envelope.response();
            if ("ACQ.REFUND_NOT_EXIST".equals(provider.subCode())
                    || "ACQ.TRADE_NOT_EXIST".equals(provider.subCode())) {
                return new ProviderRefundQueryResult(
                        ProviderRefundState.NOT_FOUND, null, "ALIPAY_REFUND_NOT_FOUND");
            }
            if (!"10000".equals(provider.code())) {
                throw new PaymentProviderCommunicationException("支付宝退款查询业务状态异常");
            }
            final ProviderRefundState state = "REFUND_SUCCESS".equals(provider.refundStatus())
                    ? ProviderRefundState.SUCCEEDED : ProviderRefundState.PROCESSING;
            return new ProviderRefundQueryResult(
                    state, provider.tradeNumber(), "ALIPAY_REFUND_" + safeState(provider.refundStatus()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝退款查询被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝退款查询连接或解析失败", exception);
        }
    }

    private String wechatAuthorization(
            PaymentConfigurationRecord configuration,
            String path,
            long timestamp,
            String nonce,
            PrivateKey privateKey) {
        final String signature = PaymentProtocolSupport.sign(
                "GET\n" + path + "\n" + timestamp + "\n" + nonce + "\n\n", privateKey);
        return "WECHATPAY2-SHA256-RSA2048 mchid=\"" + configuration.merchantId()
                + "\",nonce_str=\"" + nonce + "\",timestamp=\"" + timestamp
                + "\",serial_no=\"" + configuration.merchantSerialNumber()
                + "\",signature=\"" + signature + "\"";
    }

    private ProviderRefundState wechatRefundState(String status) {
        return switch (safeState(status)) {
            case "SUCCESS" -> ProviderRefundState.SUCCEEDED;
            case "CLOSED", "ABNORMAL" -> ProviderRefundState.FAILED;
            default -> ProviderRefundState.PROCESSING;
        };
    }

    private String safeState(String state) {
        return state == null || state.isBlank() ? "UNKNOWN" : state;
    }
}
