package com.dongclaw.backend.module.security.model.record;

public record SecurityCredentialRotationCreation(
        String publicId,
        long previousCredentialId,
        long newCredentialId,
        String reason,
        long administratorId) {
}
