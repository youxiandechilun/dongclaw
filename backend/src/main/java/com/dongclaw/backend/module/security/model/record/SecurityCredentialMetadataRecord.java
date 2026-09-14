package com.dongclaw.backend.module.security.model.record;

import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;

import java.time.OffsetDateTime;

public record SecurityCredentialMetadataRecord(
        long id,
        String publicId,
        SecurityCredentialPurpose purpose,
        SecurityCredentialStatus status,
        String maskedSummary,
        SecurityCipherAlgorithm cipherAlgorithm,
        String keyVersion,
        OffsetDateTime expiresAt,
        OffsetDateTime lastValidatedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
