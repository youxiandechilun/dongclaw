package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.order.ProviderOrderCloseResult;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeCloseEnvelope;
import com.dongclaw.backend.module.payment.provider.model.alipay.AlipayTradeQueryRequest;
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
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class PaymentOrderCloseClient {

    private static final URI ALIPAY_ENDPOINT = URI.create("https://openapi.alipay.com/gateway.do");
    private static final Duration TIMEOUT = Duration.ofSeconds(12);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public PaymentOrderCloseClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    PaymentOrderCloseClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public ProviderOrderCloseResult close(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        return configuration.channelCode() == PaymentChannelCode.WECHAT_PAY
                ? closeWechat(configuration, privateKeyValue, orderNumber)
                : closeAlipay(configuration, privateKeyValue, orderNumber);
    }

    private ProviderOrderCloseResult closeWechat(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        final String encodedOrder = URLEncoder.encode(orderNumber, StandardCharsets.UTF_8).replace("+", "%20");
        final String path = "/v3/pay/transactions/out-trade-no/" + encodedOrder + "/close";
        final URI endpoint = URI.create("https://api.mch.weixin.qq.com" + path);
        final String body = "{\"mchid\":\"" + configuration.merchantId() + "\"}";
        final long timestamp = Instant.now().getEpochSecond();
        final String nonce = UUID.randomUUID().toString().replace("-", "");
        final String signature = PaymentProtocolSupport.sign(
                "POST\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + body + "\n",
                PaymentKeySupport.privateKey(privateKeyValue));
        final String authorization = "WECHATPAY2-SHA256-RSA2048 mchid=\"" + configuration.merchantId()
                + "\",nonce_str=\"" + nonce + "\",timestamp=\"" + timestamp
                + "\",serial_no=\"" + configuration.merchantSerialNumber()
                + "\",signature=\"" + signature + "\"";
        final HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(TIMEOUT)
                .header("Content-Type", "application/json").header("Authorization", authorization)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return response.statusCode() == 204
                    ? new ProviderOrderCloseResult(true, "WECHAT_ORDER_CLOSED", "微信支付订单已关闭")
                    : new ProviderOrderCloseResult(false, "WECHAT_CLOSE_HTTP_" + response.statusCode(),
                    "微信支付未确认关闭订单");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("微信支付关闭订单被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("微信支付关闭订单连接失败", exception);
        }
    }

    private ProviderOrderCloseResult closeAlipay(
            PaymentConfigurationRecord configuration,
            char[] privateKeyValue,
            String orderNumber) {
        try {
            final String business = objectMapper.writeValueAsString(new AlipayTradeQueryRequest(orderNumber));
            final List<AlipayParameter> parameters = PaymentProtocolSupport.alipayParameters(
                    configuration, "alipay.trade.close", business);
            parameters.add(new AlipayParameter(
                    "sign", PaymentProtocolSupport.sign(
                    PaymentProtocolSupport.canonical(parameters), PaymentKeySupport.privateKey(privateKeyValue))));
            final HttpRequest request = HttpRequest.newBuilder(ALIPAY_ENDPOINT).timeout(TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(PaymentProtocolSupport.form(parameters))).build();
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return new ProviderOrderCloseResult(false, "ALIPAY_CLOSE_HTTP_" + response.statusCode(),
                        "支付宝未确认关闭订单");
            }
            final AlipayTradeCloseEnvelope envelope = objectMapper.readValue(
                    response.body(), AlipayTradeCloseEnvelope.class);
            if (envelope.response() == null || envelope.sign() == null
                    || !PaymentProtocolSupport.verifyAlipayObject(
                    response.body(), envelope.sign(), PaymentKeySupport.publicKey(configuration.providerPublicKey()),
                    "alipay_trade_close_response")) {
                return new ProviderOrderCloseResult(false, "ALIPAY_CLOSE_SIGNATURE_INVALID",
                        "支付宝关闭订单响应验签失败");
            }
            return "10000".equals(envelope.response().code())
                    ? new ProviderOrderCloseResult(true, "ALIPAY_ORDER_CLOSED", "支付宝订单已关闭")
                    : new ProviderOrderCloseResult(false,
                    envelope.response().subCode() == null ? "ALIPAY_CLOSE_REJECTED" : envelope.response().subCode(),
                    "支付宝未确认关闭订单");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderCommunicationException("支付宝关闭订单被中断", exception);
        } catch (IOException exception) {
            throw new PaymentProviderCommunicationException("支付宝关闭订单连接或解析失败", exception);
        }
    }
}
