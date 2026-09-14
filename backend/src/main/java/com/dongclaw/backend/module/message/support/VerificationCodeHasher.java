package com.dongclaw.backend.module.message.support;

import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Arrays;

@Component
public class VerificationCodeHasher {

    private static final int SALT_BYTES = 16;

    private final SecureRandom secureRandom = new SecureRandom();

    public GeneratedVerificationCode generate(
            int length,
            String recipientHash,
            VerificationPurpose purpose) {
        final char[] value = new char[length];
        for (int index = 0; index < value.length; index++) {
            value[index] = (char) ('0' + secureRandom.nextInt(10));
        }
        final byte[] saltBytes = new byte[SALT_BYTES];
        secureRandom.nextBytes(saltBytes);
        final String salt = Base64.getUrlEncoder().withoutPadding().encodeToString(saltBytes);
        return new GeneratedVerificationCode(
                value,
                salt,
                digest(value, salt, recipientHash, purpose));
    }

    public boolean matches(
            char[] candidate,
            String salt,
            String recipientHash,
            VerificationPurpose purpose,
            String expectedDigest) {
        final byte[] actual = HexFormat.of().parseHex(digest(
                candidate,
                salt,
                recipientHash,
                purpose));
        final byte[] expected = HexFormat.of().parseHex(expectedDigest);
        return MessageDigest.isEqual(actual, expected);
    }

    private String digest(
            char[] value,
            String salt,
            String recipientHash,
            VerificationPurpose purpose) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) ':');
            final ByteBuffer encoded = StandardCharsets.UTF_8.encode(CharBuffer.wrap(value));
            final byte[] valueBytes = new byte[encoded.remaining()];
            encoded.get(valueBytes);
            digest.update(valueBytes);
            Arrays.fill(valueBytes, (byte) 0);
            digest.update((byte) ':');
            digest.update(recipientHash.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) ':');
            digest.update(purpose.name().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 摘要算法不可用", exception);
        }
    }
}
