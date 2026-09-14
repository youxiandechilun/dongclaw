package com.dongclaw.backend.module.security.model.record;

import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;

import java.time.OffsetDateTime;

public record SecurityCredentialRecord(
        long id,
        String publicId,
        SecurityCredentialPurpose purpose,
        SecurityCredentialStatus status,
        String maskedSummary,
        SecurityCipherAlgorithm cipherAlgorithm,
        String keyVersion,
        byte[] nonce,
        byte[] encryptedValue,
        Long rotatedFromId,
        OffsetDateTime expiresAt,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime revokedAt,
        long createdBy,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public SecurityCredentialRecord {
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
