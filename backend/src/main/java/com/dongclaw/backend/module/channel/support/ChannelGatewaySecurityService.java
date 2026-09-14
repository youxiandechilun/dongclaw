package com.dongclaw.backend.module.channel.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;

@Service
public class ChannelGatewaySecurityService {

    private static final long SIGNATURE_WINDOW_SECONDS = 300;

    private final SecurityCredentialService credentialService;

    public ChannelGatewaySecurityService(SecurityCredentialService credentialService) {
        this.credentialService = credentialService;
    }

    public void verify(
            ChannelRecords.Configuration channel,
            String timestamp, String signature, String canonicalPayload) {
        final long epochSecond;
        try {
            epochSecond = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            throw forbidden("渠道回调时间戳无效");
        }
        if (Math.abs(Instant.now().getEpochSecond() - epochSecond) > SIGNATURE_WINDOW_SECONDS) {
            throw forbidden("渠道回调已超过签名时间窗口");
        }
        final char[] secret = credentialService.resolveActive(
                channel.credentialPublicId(), SecurityCredentialPurpose.CHAT_CHANNEL_SECRET);
        try {
            final byte[] expected = hmac(secret, timestamp + "\n" + canonicalPayload);
            final byte[] actual;
            try {
                actual = HexFormat.of().parseHex(signature);
            } catch (IllegalArgumentException exception) {
                throw forbidden("渠道回调签名格式无效");
            }
            if (!MessageDigest.isEqual(expected, actual)) {
                throw forbidden("渠道回调签名无效");
            }
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    public String identityHash(
            ChannelRecords.Configuration channel, String platformUserId) {
        final char[] secret = credentialService.resolveActive(
                channel.credentialPublicId(), SecurityCredentialPurpose.CHAT_CHANNEL_SECRET);
        try {
            return HexFormat.of().formatHex(hmac(
                    secret, channel.platformKey().name() + "\n" + platformUserId));
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private byte[] hmac(char[] secret, String value) {
        try {
            final Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    new String(secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("HMAC-SHA256 签名算法不可用", exception);
        }
    }

    private BusinessException forbidden(String message) {
        return new BusinessException(BusinessCode.AUTH_FORBIDDEN, message);
    }
}
