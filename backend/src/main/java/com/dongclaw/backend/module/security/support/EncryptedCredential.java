package com.dongclaw.backend.module.security.support;

import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;

public record EncryptedCredential(
        SecurityCipherAlgorithm algorithm,
        String keyVersion,
        byte[] nonce,
        byte[] encryptedValue) {

    public EncryptedCredential {
        nonce = nonce.clone();
        encryptedValue = encryptedValue.clone();
    }

    @Override
    public byte[] nonce() {
        return nonce.clone();
    }

    @Override
    public byte[] encryptedValue() {
        return encryptedValue.clone();
    }
}
