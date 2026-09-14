package com.dongclaw.backend.module.payment.provider;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

final class PaymentKeySupport {

    private PaymentKeySupport() {
    }

    static PrivateKey privateKey(char[] pem) {
        final byte[] source = utf8(pem);
        final byte[] der = decodePem(source, "PRIVATE KEY");
        Arrays.fill(source, (byte) 0);
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException exception) {
            throw new PaymentProviderCommunicationException("支付私钥格式无效，需要 RSA PKCS#8 PEM", exception);
        } finally {
            Arrays.fill(der, (byte) 0);
        }
    }

    static PublicKey publicKey(String pem) {
        try {
            if (pem.contains("BEGIN CERTIFICATE")) {
                final X509Certificate certificate = (X509Certificate) CertificateFactory
                        .getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(pem.getBytes(StandardCharsets.US_ASCII)));
                certificate.checkValidity();
                return certificate.getPublicKey();
            }
            final byte[] der = decodePem(
                    pem.getBytes(StandardCharsets.US_ASCII),
                    "PUBLIC KEY");
            try {
                return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            } finally {
                Arrays.fill(der, (byte) 0);
            }
        } catch (GeneralSecurityException exception) {
            throw new PaymentProviderCommunicationException("支付平台公钥或证书格式无效", exception);
        }
    }

    private static byte[] decodePem(byte[] source, String type) {
        final String text = new String(source, StandardCharsets.US_ASCII)
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s", "");
        try {
            return Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException exception) {
            throw new PaymentProviderCommunicationException("支付密钥 PEM 编码无效", exception);
        }
    }

    private static byte[] utf8(char[] value) {
        final ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(value));
        final byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }
}
