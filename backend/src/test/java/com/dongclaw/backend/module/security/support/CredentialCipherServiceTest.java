package com.dongclaw.backend.module.security.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialCipherServiceTest {

    private static final String MASTER_KEY =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Test
    void shouldEncryptWithRandomNonceAndAuthenticateCredentialMetadata() {
        final CredentialCipherService service = new CredentialCipherService(MASTER_KEY);
        final String publicId = "01K00000000000000000000000";
        final EncryptedCredential first = service.encrypt(
                publicId,
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                "provider-secret-value");
        final EncryptedCredential second = service.encrypt(
                publicId,
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                "provider-secret-value");

        assertThat(first.nonce()).isNotEqualTo(second.nonce());
        assertThat(first.encryptedValue()).isNotEqualTo(second.encryptedValue());
        final char[] decrypted = service.decrypt(
                publicId,
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                first.algorithm(),
                first.keyVersion(),
                first.nonce(),
                first.encryptedValue());
        assertThat(decrypted).containsExactly("provider-secret-value".toCharArray());
        Arrays.fill(decrypted, '\0');

        assertThatThrownBy(() -> service.decrypt(
                publicId,
                SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                first.algorithm(),
                first.keyVersion(),
                first.nonce(),
                first.encryptedValue()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectUseWhenMasterKeyIsMissing() {
        final CredentialCipherService service = new CredentialCipherService("");

        assertThatThrownBy(() -> service.encrypt(
                "01K00000000000000000000000",
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                "secret"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.SECURITY_CREDENTIAL_MASTER_KEY_UNAVAILABLE));
    }
}
