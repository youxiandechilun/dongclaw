package com.dongclaw.backend.module.security.model.record.event;

import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;

import java.time.OffsetDateTime;

public record SecurityLoginEventCreation(
        String publicId,
        PrincipalType principalType,
        String principalPublicId,
        AuthenticationMethod authenticationMethod,
        LoginOutcome outcome,
        String businessCode,
        String ipAddressMasked,
        String ipAddressHash,
        String requestId,
        OffsetDateTime occurredAt) {
}
