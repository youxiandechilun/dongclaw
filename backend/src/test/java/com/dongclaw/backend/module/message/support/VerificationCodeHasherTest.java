package com.dongclaw.backend.module.message.support;

import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationCodeHasherTest {

    private final VerificationCodeHasher hasher = new VerificationCodeHasher();

    @Test
    void shouldGenerateRandomSaltedCodeAndVerifyWithoutStoringPlaintext() {
        final String recipientHash = IdentityProtection.phoneHash("13800138000");
        final GeneratedVerificationCode first = hasher.generate(
                6, recipientHash, VerificationPurpose.LOGIN);
        final GeneratedVerificationCode second = hasher.generate(
                6, recipientHash, VerificationPurpose.LOGIN);
        try {
            assertThat(first.value()).hasSize(6);
            assertThat(new String(first.value())).matches("[0-9]{6}");
            assertThat(second.value()).hasSize(6);
            assertThat(new String(second.value())).matches("[0-9]{6}");
            assertThat(first.salt()).isNotEqualTo(second.salt());
            assertThat(first.digest()).isNotEqualTo(second.digest());
            assertThat(first.digest()).doesNotContain(new String(first.value()));
            assertThat(hasher.matches(
                    first.value(),
                    first.salt(),
                    recipientHash,
                    VerificationPurpose.LOGIN,
                    first.digest())).isTrue();
            assertThat(hasher.matches(
                    "000000".toCharArray(),
                    first.salt(),
                    recipientHash,
                    VerificationPurpose.LOGIN,
                    first.digest())).isFalse();
        } finally {
            Arrays.fill(first.value(), '\0');
            Arrays.fill(second.value(), '\0');
        }
    }
}
