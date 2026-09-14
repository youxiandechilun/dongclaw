package com.dongclaw.backend.module.security.model.response;

import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;

import java.time.OffsetDateTime;

public record SecurityLoginEventResponse(
        String recordId, PrincipalType principalType, String principalId,
        AuthenticationMethod authenticationMethod, LoginOutcome outcome,
        String businessCode, String ipAddressMasked, String requestId,
        OffsetDateTime occurredAt) {
}
