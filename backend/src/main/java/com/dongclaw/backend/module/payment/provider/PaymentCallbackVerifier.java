package com.dongclaw.backend.module.payment.provider;

import com.dongclaw.backend.module.payment.model.callback.AlipayCallbackRequest;
import com.dongclaw.backend.module.payment.model.callback.VerifiedPaymentNotification;
import com.dongclaw.backend.module.payment.model.callback.WechatCallbackEnvelope;
import com.dongclaw.backend.module.payment.model.callback.WechatDecryptedTransaction;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Signature;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;

@Component
public class PaymentCallbackVerifier {

    private static final Duration WECHAT_MAX_CLOCK_SKEW = Duration.ofMinutes(5);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ALIPAY_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ObjectMapper objectMapper;

    public PaymentCallbackVerifier(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Verification verifyWechat(
            PaymentConfigurationRecord configuration,
            String timestamp,
            String nonce,
            String encodedSignature,
            String body,
            char[] apiV3Key) {
        final String payloadSha = sha256(body);
        if (!hasText(timestamp) || !hasText(nonce) || !hasText(encodedSignature)) {
            return rejected(false, payloadSha, "WECHAT_SIGNATURE_HEADERS_MISSING", "微信支付签名请求头不完整");
        }
        if (!freshWechatTimestamp(timestamp)) {
            return rejected(false, payloadSha, "WECHAT_TIMESTAMP_INVALID", "微信支付回调时间戳无效或超出允许偏差");
        }
        if (!verifyRsa(timestamp + "\n" + nonce + "\n" + body + "\n",
                encodedSignature, configuration.providerPublicKey())) {
            return rejected(false, payloadSha, "WECHAT_SIGNATURE_INVALID", "微信支付回调签名校验失败");
        }
        try {
            final WechatCallbackEnvelope envelope = objectMapper.readValue(body, WechatCallbackEnvelope.class);
            if (envelope.resource() == null || !hasText(envelope.id()) || !hasText(envelope.eventType())) {
                return rejected(true, payloadSha, "WECHAT_PAYLOAD_INVALID", "微信支付回调结构不完整");
            }
            final String decrypted = decryptWechatResource(envelope.resource(), apiV3Key);
            final WechatDecryptedTransaction transaction = objectMapper.readValue(
                    decrypted, WechatDecryptedTransaction.class);
            final String validationCode = validateWechat(configuration, envelope, transaction);
            if (validationCode != null) {
                return rejected(true, envelope.id(), payloadSha, validationCode, "微信支付回调业务字段校验失败");
            }
            final VerifiedPaymentNotification notification = new VerifiedPaymentNotification(
                    configuration.channelId(), configuration.id(), configuration.channelCode(),
                    envelope.id(), transaction.transactionId(), transaction.outTradeNo(),
                    envelope.eventType(), transaction.amount().total(),
                    OffsetDateTime.parse(transaction.successTime()), payloadSha);
            return accepted(notification);
        } catch (Exception exception) {
            return rejected(true, payloadSha, "WECHAT_PAYLOAD_DECRYPT_FAILED", "微信支付回调解密或解析失败");
        }
    }

    public Verification verifyAlipay(
            PaymentConfigurationRecord configuration,
            AlipayCallbackRequest request,
            String rawBody) {
        final String payloadSha = sha256(rawBody);
        if (request.duplicatedParameter() || !"RSA2".equals(request.signType()) || !hasText(request.sign())) {
            return rejected(false, request.notifyId(), payloadSha,
                    "ALIPAY_SIGNATURE_FIELDS_INVALID", "支付宝回调签名字段不合法");
        }
        final String canonical = request.signedParameters().stream()
                .filter(parameter -> !"sign".equals(parameter.name())
                        && !"sign_type".equals(parameter.name())
                        && hasText(parameter.value()))
                .sorted(Comparator.comparing(AlipayCallbackRequest.SignedParameter::name))
                .map(parameter -> parameter.name() + "=" + parameter.value())
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
        if (!verifyRsa(canonical, request.sign(), configuration.providerPublicKey())) {
            return rejected(false, request.notifyId(), payloadSha,
                    "ALIPAY_SIGNATURE_INVALID", "支付宝回调签名校验失败");
        }
        try {
            final String validationCode = validateAlipay(configuration, request);
            if (validationCode != null) {
                return rejected(true, request.notifyId(), payloadSha, validationCode, "支付宝回调业务字段校验失败");
            }
            final VerifiedPaymentNotification notification = new VerifiedPaymentNotification(
                    configuration.channelId(), configuration.id(), configuration.channelCode(),
                    request.notifyId(), request.tradeNumber(), request.merchantOrderNumber(),
                    request.tradeStatus(), amountFen(request.totalAmount()),
                    LocalDateTime.parse(request.paidAt(), ALIPAY_TIME)
                            .atZone(BUSINESS_ZONE).toOffsetDateTime(), payloadSha);
            return accepted(notification);
        } catch (ArithmeticException | DateTimeException | IllegalArgumentException exception) {
            return rejected(true, request.notifyId(), payloadSha,
                    "ALIPAY_PAYLOAD_INVALID", "支付宝回调金额或支付时间格式无效");
        }
    }

    private String validateWechat(
            PaymentConfigurationRecord configuration,
            WechatCallbackEnvelope envelope,
            WechatDecryptedTransaction transaction) {
        if (!"TRANSACTION.SUCCESS".equals(envelope.eventType())
                || !"SUCCESS".equals(transaction.tradeState())) {
            return "WECHAT_TRADE_NOT_SUCCESS";
        }
        if (!configuration.appId().equals(transaction.appid())
                || !configuration.merchantId().equals(transaction.mchid())) {
            return "WECHAT_MERCHANT_MISMATCH";
        }
        if (!hasText(transaction.outTradeNo()) || !hasText(transaction.transactionId())
                || transaction.amount() == null || transaction.amount().total() <= 0
                || !"CNY".equals(transaction.amount().currency()) || !hasText(transaction.successTime())) {
            return "WECHAT_TRANSACTION_INVALID";
        }
        return null;
    }

    private String validateAlipay(
            PaymentConfigurationRecord configuration,
            AlipayCallbackRequest request) {
        if (!hasText(request.notifyId()) || !hasText(request.tradeNumber())
                || !hasText(request.merchantOrderNumber()) || !hasText(request.totalAmount())
                || !hasText(request.paidAt())) {
            return "ALIPAY_PAYLOAD_INCOMPLETE";
        }
        if (!configuration.appId().equals(request.appId())) {
            return "ALIPAY_APP_ID_MISMATCH";
        }
        if (!"TRADE_SUCCESS".equals(request.tradeStatus())
                && !"TRADE_FINISHED".equals(request.tradeStatus())) {
            return "ALIPAY_TRADE_NOT_SUCCESS";
        }
        return amountFen(request.totalAmount()) > 0 ? null : "ALIPAY_AMOUNT_INVALID";
    }

    private String decryptWechatResource(WechatCallbackEnvelope.Resource resource, char[] apiV3Key)
            throws GeneralSecurityException {
        if (!"AEAD_AES_256_GCM".equals(resource.algorithm()) || apiV3Key.length != 32
                || !hasText(resource.ciphertext()) || !hasText(resource.nonce())) {
            throw new GeneralSecurityException("微信支付加密资源参数不合法");
        }
        final byte[] key = utf8(apiV3Key);
        try {
            final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(128, resource.nonce().getBytes(StandardCharsets.UTF_8)));
            if (resource.associatedData() != null) {
                cipher.updateAAD(resource.associatedData().getBytes(StandardCharsets.UTF_8));
            }
            return new String(cipher.doFinal(Base64.getDecoder().decode(resource.ciphertext())),
                    StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private boolean freshWechatTimestamp(String timestamp) {
        try {
            final Instant callbackTime = Instant.ofEpochSecond(Long.parseLong(timestamp));
            return Duration.between(callbackTime, Instant.now()).abs().compareTo(WECHAT_MAX_CLOCK_SKEW) <= 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private boolean verifyRsa(String content, String encodedSignature, String publicKey) {
        try {
            final Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(PaymentKeySupport.publicKey(publicKey));
            verifier.update(content.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(encodedSignature));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }

    private long amountFen(String amountYuan) {
        return new BigDecimal(amountYuan).movePointRight(2).longValueExact();
    }

    private Verification accepted(VerifiedPaymentNotification notification) {
        return new Verification(true, true, notification, notification.providerEventId(),
                notification.payloadSha256(), "PAYMENT_CALLBACK_VERIFIED", "支付回调验签和业务字段校验通过");
    }

    private Verification rejected(boolean signatureValid, String payloadSha, String code, String message) {
        return rejected(signatureValid, null, payloadSha, code, message);
    }

    private Verification rejected(
            boolean signatureValid,
            String eventId,
            String payloadSha,
            String code,
            String message) {
        final String safeEventId = hasText(eventId) ? eventId : "UNVERIFIED_" + payloadSha;
        return new Verification(false, signatureValid, null, safeEventId, payloadSha, code, message);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("支付回调摘要算法不可用", exception);
        }
    }

    private byte[] utf8(char[] value) {
        final ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(value));
        final byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record Verification(
            boolean accepted,
            boolean signatureValid,
            VerifiedPaymentNotification notification,
            String providerEventId,
            String payloadSha256,
            String code,
            String message) {
    }
}
