package com.dongclaw.backend.common.util;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.security.SecureRandom;

@Component
public class PublicIdGenerator {

    private static final char[] CROCKFORD_BASE32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final BigInteger BASE = BigInteger.valueOf(32);

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        final byte[] value = new byte[16];
        final long timestamp = System.currentTimeMillis();
        value[0] = (byte) (timestamp >>> 40);
        value[1] = (byte) (timestamp >>> 32);
        value[2] = (byte) (timestamp >>> 24);
        value[3] = (byte) (timestamp >>> 16);
        value[4] = (byte) (timestamp >>> 8);
        value[5] = (byte) timestamp;
        final byte[] entropy = new byte[10];
        secureRandom.nextBytes(entropy);
        System.arraycopy(entropy, 0, value, 6, entropy.length);
        return encode(value);
    }

    private String encode(byte[] value) {
        BigInteger remaining = new BigInteger(1, value);
        final char[] encoded = new char[26];
        for (int index = encoded.length - 1; index >= 0; index--) {
            final BigInteger[] division = remaining.divideAndRemainder(BASE);
            encoded[index] = CROCKFORD_BASE32[division[1].intValue()];
            remaining = division[0];
        }
        return new String(encoded);
    }
}
