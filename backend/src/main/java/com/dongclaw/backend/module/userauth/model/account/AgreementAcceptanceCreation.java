package com.dongclaw.backend.module.userauth.model.account;

import java.time.OffsetDateTime;

public record AgreementAcceptanceCreation(
        String publicId,
        long userId,
        String documentKey,
        String documentVersion,
        OffsetDateTime acceptedAt) {
}
