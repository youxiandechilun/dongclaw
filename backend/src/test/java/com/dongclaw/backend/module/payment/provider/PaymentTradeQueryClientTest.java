package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundState;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentTradeQueryClientTest {

    private static KeyPair keyPair;

    @BeforeAll
    static void createKeyPair() throws Exception {
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @Test
    void shouldVerifyWechatProcessingRefundResponse() throws Exception {
        final String body = """
                {"refund_id":"5030000000001","out_refund_no":"RF001","status":"PROCESSING"}
                """;
        final HttpResponse<String> response = response(
                200, body, wechatHeaders(body, keyPair.getPrivate()));
        final PaymentTradeQueryClient client = client(response);

        final var result = client.queryRefund(
                configuration(PaymentChannelCode.WECHAT_PAY), privateKeyPem(), "ORDER001", "RF001");

        assertThat(result.state()).isEqualTo(ProviderRefundState.PROCESSING);
        assertThat(result.providerRefundId()).isEqualTo("5030000000001");
        assertThat(result.resultCode()).isEqualTo("WECHAT_REFUND_PROCESSING");
    }

    @Test
    void shouldRejectWechatRefundResponseWithInvalidSignature() throws Exception {
        final String body = """
                {"refund_id":"5030000000002","out_refund_no":"RF002","status":"SUCCESS"}
                """;
        final HttpResponse<String> response = response(200, body, HttpHeaders.of(
                Map.of(
                        "Wechatpay-Timestamp", List.of("1786795200"),
                        "Wechatpay-Nonce", List.of("refund-nonce"),
                        "Wechatpay-Signature", List.of("invalid")),
                (name, value) -> true));

        assertThatThrownBy(() -> client(response).queryRefund(
                configuration(PaymentChannelCode.WECHAT_PAY), privateKeyPem(), "ORDER002", "RF002"))
                .isInstanceOf(PaymentProviderCommunicationException.class);
    }

    @Test
    void shouldVerifyAlipaySuccessfulRefundResponse() throws Exception {
        final String content = """
                {"code":"10000","msg":"Success","trade_no":"202608150001",
                 "out_trade_no":"ORDER003","out_request_no":"RF003",
                 "refund_status":"REFUND_SUCCESS"}
                """.replace("\n", "").replace(" ", "");
        final String body = "{\"alipay_trade_fastpay_refund_query_response\":" + content
                + ",\"sign\":\"" + sign(content, keyPair.getPrivate()) + "\"}";

        final var result = client(response(200, body, HttpHeaders.of(Map.of(), (name, value) -> true)))
                .queryRefund(configuration(PaymentChannelCode.ALIPAY), privateKeyPem(), "ORDER003", "RF003");

        assertThat(result.state()).isEqualTo(ProviderRefundState.SUCCEEDED);
        assertThat(result.providerRefundId()).isEqualTo("202608150001");
        assertThat(result.resultCode()).isEqualTo("ALIPAY_REFUND_REFUND_SUCCESS");
    }

    @Test
    void shouldConfirmWechatOrderCloseOnlyOnNoContentResponse() throws Exception {
        final var successful = closeClient(response(
                204, "", HttpHeaders.of(Map.of(), (name, value) -> true)))
                .close(configuration(PaymentChannelCode.WECHAT_PAY), privateKeyPem(), "ORDER004");
        final var uncertain = closeClient(response(
                500, "{}", HttpHeaders.of(Map.of(), (name, value) -> true)))
                .close(configuration(PaymentChannelCode.WECHAT_PAY), privateKeyPem(), "ORDER004");

        assertThat(successful.closed()).isTrue();
        assertThat(successful.resultCode()).isEqualTo("WECHAT_ORDER_CLOSED");
        assertThat(uncertain.closed()).isFalse();
        assertThat(uncertain.resultCode()).isEqualTo("WECHAT_CLOSE_HTTP_500");
    }

    @Test
    void shouldVerifyAlipayOrderCloseResponse() throws Exception {
        final String content = """
                {"code":"10000","msg":"Success","trade_no":"202608150004",
                 "out_trade_no":"ORDER004"}
                """.replace("\n", "").replace(" ", "");
        final String body = "{\"alipay_trade_close_response\":" + content
                + ",\"sign\":\"" + sign(content, keyPair.getPrivate()) + "\"}";

        final var result = closeClient(response(
                200, body, HttpHeaders.of(Map.of(), (name, value) -> true)))
                .close(configuration(PaymentChannelCode.ALIPAY), privateKeyPem(), "ORDER004");

        assertThat(result.closed()).isTrue();
        assertThat(result.resultCode()).isEqualTo("ALIPAY_ORDER_CLOSED");
    }

    private PaymentTradeQueryClient client(HttpResponse<String> response) throws Exception {
        final HttpClient httpClient = mock(HttpClient.class);
        doReturn(response).when(httpClient).send(any(), any());
        return new PaymentTradeQueryClient(new ObjectMapper(), httpClient);
    }

    private PaymentOrderCloseClient closeClient(HttpResponse<String> response) throws Exception {
        final HttpClient httpClient = mock(HttpClient.class);
        doReturn(response).when(httpClient).send(any(), any());
        return new PaymentOrderCloseClient(new ObjectMapper(), httpClient);
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> response(int status, String body, HttpHeaders headers) {
        final HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        when(response.headers()).thenReturn(headers);
        return response;
    }

    private HttpHeaders wechatHeaders(String body, PrivateKey privateKey) throws Exception {
        final String timestamp = "1786795200";
        final String nonce = "refund-nonce";
        final String signature = sign(timestamp + "\n" + nonce + "\n" + body + "\n", privateKey);
        return HttpHeaders.of(Map.of(
                "Wechatpay-Timestamp", List.of(timestamp),
                "Wechatpay-Nonce", List.of(nonce),
                "Wechatpay-Signature", List.of(signature)), (name, value) -> true);
    }

    private PaymentConfigurationRecord configuration(PaymentChannelCode channelCode) {
        final boolean wechat = channelCode == PaymentChannelCode.WECHAT_PAY;
        final OffsetDateTime now = OffsetDateTime.now();
        return new PaymentConfigurationRecord(
                11, "01ARZ3NDEKTSV4RRFFQ69G5FAV", 12,
                "01ARZ3NDEKTSV4RRFFQ69G5FAW", channelCode,
                wechat ? "微信支付" : "支付宝", 1, PaymentConfigurationStatus.ACTIVE,
                PaymentEnvironment.PRODUCTION, wechat ? "wx-test-app" : "alipay-test-app",
                wechat ? "1900000109" : null, wechat ? "SERIAL" : null,
                "01ARZ3NDEKTSV4RRFFQ69G5FAX", null, publicKeyPem(),
                "https://example.com/callback", true, true, null,
                "VALID", "通过", now, null, null, now, null, 1, 0, now, now);
    }

    private char[] privateKeyPem() {
        return ("-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----").toCharArray();
    }

    private String publicKeyPem() {
        return "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
    }

    private String sign(String content, PrivateKey privateKey) throws Exception {
        final Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }
}
