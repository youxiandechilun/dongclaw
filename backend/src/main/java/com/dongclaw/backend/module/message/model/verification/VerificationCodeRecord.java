package com.dongclaw.backend.module.message.model.verification;

import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;

import java.time.OffsetDateTime;

public record VerificationCodeRecord(
        long id,
        String publicId,
        long deliveryId,
        long configurationId,
        VerificationPurpose purpose,
        String recipientHash,
        String recipientMasked,
        String requestIpHash,
        String codeDigest,
        String codeSalt,
        int maxFailedAttempts,
        int lockSeconds,
        int failedAttempts,
        OffsetDateTime lockedUntil,
        OffsetDateTime expiresAt,
        OffsetDateTime consumedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
