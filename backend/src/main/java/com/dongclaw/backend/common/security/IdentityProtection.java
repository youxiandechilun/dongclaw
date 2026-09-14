package com.dongclaw.backend.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class IdentityProtection {

    private IdentityProtection() {
    }

    public static String phoneHash(String phoneNumber) {
        return sha256("dongclaw:phone:" + phoneNumber);
    }

    public static String ipHash(String ipAddress) {
        return sha256("dongclaw:ip:" + ipAddress);
    }

    public static String maskPhone(String phoneNumber) {
        return phoneNumber.substring(0, 3) + "****" + phoneNumber.substring(7);
    }

    public static String maskIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return "UNKNOWN";
        }
        if (ipAddress.contains(":")) {
            final String[] parts = ipAddress.split(":", -1);
            return parts[0] + ":" + (parts.length > 1 ? parts[1] : "") + "::****";
        }
        final String[] parts = ipAddress.split("\\.", -1);
        return parts.length == 4 ? parts[0] + "." + parts[1] + ".*.*" : "***";
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 摘要算法不可用", exception);
        }
    }
}
