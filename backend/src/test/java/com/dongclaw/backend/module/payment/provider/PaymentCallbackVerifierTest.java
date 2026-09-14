package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.callback.AlipayCallbackRequest;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentCallbackVerifierTest {

    private static KeyPair keyPair;
    private final PaymentCallbackVerifier verifier = new PaymentCallbackVerifier(new ObjectMapper());

    @BeforeAll
    static void createKeyPair() throws Exception {
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @Test
    void shouldVerifyAndDecryptWechatCallback() throws Exception {
        final char[] apiKey = "0123456789abcdef0123456789abcdef".toCharArray();
        final String nonce = "0123456789ab";
        final String associatedData = "transaction";
        final String transaction = """
                {"mchid":"1900000109","appid":"wx-test-app","out_trade_no":"DCORDER001",
                 "transaction_id":"4200000000001","trade_state":"SUCCESS",
                 "success_time":"2026-08-15T21:00:00+08:00",
                 "amount":{"total":990,"currency":"CNY"}}
                """;
        final String ciphertext = encrypt(transaction, apiKey, nonce, associatedData);
        final String body = """
                {"id":"EVT_WECHAT_001","create_time":"2026-08-15T21:00:01+08:00",
                 "resource_type":"encrypt-resource","event_type":"TRANSACTION.SUCCESS",
                 "summary":"支付成功","resource":{"algorithm":"AEAD_AES_256_GCM",
                 "ciphertext":"%s","associated_data":"%s","nonce":"%s",
                 "original_type":"transaction"}}
                """.formatted(ciphertext, associatedData, nonce);
        final String timestamp = Long.toString(Instant.now().getEpochSecond());
        final String signature = sign(timestamp + "\ncallback-nonce\n" + body + "\n", keyPair.getPrivate());

        final PaymentCallbackVerifier.Verification result = verifier.verifyWechat(
                configuration(PaymentChannelCode.WECHAT_PAY), timestamp, "callback-nonce",
                signature, body, apiKey);

        assertTrue(result.accepted());
        assertTrue(result.signatureValid());
        assertEquals("DCORDER001", result.notification().merchantOrderNumber());
        assertEquals("4200000000001", result.notification().providerOrderId());
        assertEquals(990, result.notification().amountFen());
    }

    @Test
    void shouldRejectInvalidWechatSignatureBeforeDecrypting() {
        final PaymentCallbackVerifier.Verification result = verifier.verifyWechat(
                configuration(PaymentChannelCode.WECHAT_PAY),
                Long.toString(Instant.now().getEpochSecond()), "nonce", "invalid", "{}",
                "0123456789abcdef0123456789abcdef".toCharArray());

        assertFalse(result.accepted());
        assertFalse(result.signatureValid());
        assertEquals("WECHAT_SIGNATURE_INVALID", result.code());
    }

    @Test
    void shouldVerifyAlipayRsa2Callback() throws Exception {
        final List<AlipayCallbackRequest.SignedParameter> signed = new ArrayList<>(List.of(
                parameter("notify_id", "notify-001"),
                parameter("notify_type", "trade_status_sync"),
                parameter("app_id", "alipay-test-app"),
                parameter("sign_type", "RSA2"),
                parameter("trade_no", "202608150001"),
                parameter("out_trade_no", "DCORDER002"),
                parameter("trade_status", "TRADE_SUCCESS"),
                parameter("total_amount", "19.90"),
                parameter("gmt_payment", "2026-08-15 21:10:00")));
        final String canonical = signed.stream()
                .filter(parameter -> !"sign_type".equals(parameter.name()))
                .sorted(Comparator.comparing(AlipayCallbackRequest.SignedParameter::name))
                .map(parameter -> parameter.name() + "=" + parameter.value())
                .reduce((left, right) -> left + "&" + right)
                .orElseThrow();
        final String signature = sign(canonical, keyPair.getPrivate());
        signed.add(parameter("sign", signature));
        final AlipayCallbackRequest request = new AlipayCallbackRequest(
                "notify-001", "trade_status_sync", "alipay-test-app", "RSA2", signature,
                "202608150001", "DCORDER002", "TRADE_SUCCESS", "19.90",
                "2026-08-15 21:10:00", signed, false);

        final PaymentCallbackVerifier.Verification result = verifier.verifyAlipay(
                configuration(PaymentChannelCode.ALIPAY), request, "raw-form-body");

        assertTrue(result.accepted());
        assertEquals(1990, result.notification().amountFen());
        assertEquals("DCORDER002", result.notification().merchantOrderNumber());
    }

    @Test
    void shouldRejectDuplicatedAlipayParameters() {
        final AlipayCallbackRequest request = new AlipayCallbackRequest(
                "notify-002", "trade_status_sync", "alipay-test-app", "RSA2", "unused",
                "trade", "order", "TRADE_SUCCESS", "1.00", "2026-08-15 21:10:00",
                List.of(parameter("notify_id", "notify-002")), true);

        final PaymentCallbackVerifier.Verification result = verifier.verifyAlipay(
                configuration(PaymentChannelCode.ALIPAY), request, "raw-form-body");

        assertFalse(result.accepted());
        assertFalse(result.signatureValid());
        assertEquals("ALIPAY_SIGNATURE_FIELDS_INVALID", result.code());
    }

    private static AlipayCallbackRequest.SignedParameter parameter(String name, String value) {
        return new AlipayCallbackRequest.SignedParameter(name, value);
    }

    private PaymentConfigurationRecord configuration(PaymentChannelCode channelCode) {
        final boolean wechat = channelCode == PaymentChannelCode.WECHAT_PAY;
        return new PaymentConfigurationRecord(
                11, "01ARZ3NDEKTSV4RRFFQ69G5FAV", 12,
                "01ARZ3NDEKTSV4RRFFQ69G5FAW", channelCode,
                wechat ? "微信支付" : "支付宝", 1, PaymentConfigurationStatus.ACTIVE,
                PaymentEnvironment.PRODUCTION, wechat ? "wx-test-app" : "alipay-test-app",
                wechat ? "1900000109" : null, wechat ? "SERIAL" : null,
                "01ARZ3NDEKTSV4RRFFQ69G5FAX", wechat ? "01ARZ3NDEKTSV4RRFFQ69G5FAY" : null,
                publicKeyPem(), "https://example.com/callback", true, true, null,
                "VALID", "通过", OffsetDateTime.now(), null, null,
                OffsetDateTime.now(), null, 1, 0, OffsetDateTime.now(), OffsetDateTime.now());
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

    private String encrypt(String plaintext, char[] apiKey, String nonce, String associatedData)
            throws Exception {
        final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(new String(apiKey).getBytes(StandardCharsets.UTF_8), "AES"),
                new GCMParameterSpec(128, nonce.getBytes(StandardCharsets.UTF_8)));
        cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(
                cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)));
    }
}
