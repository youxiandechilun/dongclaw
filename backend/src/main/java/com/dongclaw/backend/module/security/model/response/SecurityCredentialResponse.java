package com.dongclaw.backend.module.security.model.response;

import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;

import java.time.OffsetDateTime;

public record SecurityCredentialResponse(
        String credentialId,
        SecurityCredentialPurpose purpose,
        SecurityCredentialStatus status,
        String maskedSummary,
        SecurityCipherAlgorithm cipherAlgorithm,
        String keyVersion,
        OffsetDateTime expiresAt,
        OffsetDateTime lastValidatedAt,
        String version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
