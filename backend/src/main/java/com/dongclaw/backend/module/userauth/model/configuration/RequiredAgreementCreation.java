package com.dongclaw.backend.module.userauth.model.configuration;

public record RequiredAgreementCreation(
        String publicId,
        long configurationId,
        String documentKey,
        String documentVersion) {
}
