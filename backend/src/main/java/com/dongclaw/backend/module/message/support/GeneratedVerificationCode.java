package com.dongclaw.backend.module.message.support;

public record GeneratedVerificationCode(
        char[] value,
        String salt,
        String digest) {
}
