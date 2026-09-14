package com.dongclaw.backend.module.userauth.model.configuration;

public record RequiredAgreementRecord(
        String documentKey,
        String documentVersion) {

    public String compositeVersion() {
        return documentKey + ":" + documentVersion;
    }
}
