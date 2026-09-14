package com.dongclaw.backend.module.payment.provider.support;

import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.provider.PaymentProviderCommunicationException;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

public final class PaymentProtocolSupport {

    private static final DateTimeFormatter ALIPAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private PaymentProtocolSupport() {
    }

    public static List<AlipayParameter> alipayParameters(
            PaymentConfigurationRecord configuration,
            String method,
            String business) {
        final List<AlipayParameter> parameters = new ArrayList<>();
        parameters.add(new AlipayParameter("app_id", configuration.appId()));
        parameters.add(new AlipayParameter("method", method));
        parameters.add(new AlipayParameter("format", "JSON"));
        parameters.add(new AlipayParameter("charset", "utf-8"));
        parameters.add(new AlipayParameter("sign_type", "RSA2"));
        parameters.add(new AlipayParameter("timestamp", ALIPAY_TIME.format(LocalDateTime.now(BUSINESS_ZONE))));
        parameters.add(new AlipayParameter("version", "1.0"));
        parameters.add(new AlipayParameter("biz_content", business));
        return parameters;
    }

    public static String sign(String content, PrivateKey privateKey) {
        try {
            final Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(privateKey);
            signer.update(content.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (GeneralSecurityException exception) {
            throw new PaymentProviderCommunicationException("支付 RSA2 签名失败", exception);
        }
    }

    public static boolean verify(String content, String signature, PublicKey publicKey) {
        try {
            final Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(content.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }

    public static boolean verifyWechat(HttpResponse<String> response, PublicKey publicKey) {
        final String timestamp = response.headers().firstValue("Wechatpay-Timestamp").orElse(null);
        final String nonce = response.headers().firstValue("Wechatpay-Nonce").orElse(null);
        final String signature = response.headers().firstValue("Wechatpay-Signature").orElse(null);
        return timestamp != null && nonce != null && signature != null
                && verify(timestamp + "\n" + nonce + "\n" + response.body() + "\n", signature, publicKey);
    }

    public static boolean verifyAlipayObject(
            String body,
            String signature,
            PublicKey publicKey,
            String responseKey) {
        final String key = "\"" + responseKey + "\":";
        final int keyIndex = body.indexOf(key);
        final int start = keyIndex < 0 ? -1 : body.indexOf('{', keyIndex + key.length());
        if (start < 0) {
            return false;
        }
        int depth = 0;
        boolean quoted = false;
        boolean escaped = false;
        for (int index = start; index < body.length(); index++) {
            final char current = body.charAt(index);
            if (quoted) {
                if (escaped) {
                    escaped = false;
                } else if (current == '\\') {
                    escaped = true;
                } else if (current == '"') {
                    quoted = false;
                }
            } else if (current == '"') {
                quoted = true;
            } else if (current == '{') {
                depth++;
            } else if (current == '}' && --depth == 0) {
                return verify(body.substring(start, index + 1), signature, publicKey);
            }
        }
        return false;
    }

    public static String canonical(List<AlipayParameter> parameters) {
        return parameters.stream()
                .filter(parameter -> !"sign".equals(parameter.name()))
                .sorted(Comparator.comparing(AlipayParameter::name))
                .map(parameter -> parameter.name() + "=" + parameter.value())
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    public static String form(List<AlipayParameter> parameters) {
        return parameters.stream()
                .sorted(Comparator.comparing(AlipayParameter::name))
                .map(parameter -> encode(parameter.name()) + "=" + encode(parameter.value()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record AlipayParameter(String name, String value) {
    }
}
