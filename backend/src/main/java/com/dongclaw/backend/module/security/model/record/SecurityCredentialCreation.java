package com.dongclaw.backend.module.security.model.record;

import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;

import java.time.OffsetDateTime;

public record SecurityCredentialCreation(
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
        long createdBy) {
}
