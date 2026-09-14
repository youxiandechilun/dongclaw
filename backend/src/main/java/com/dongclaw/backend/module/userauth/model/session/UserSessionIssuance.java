package com.dongclaw.backend.module.userauth.model.session;

import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;

public record UserSessionIssuance(
        long sessionId,
        UserSessionResponse response) {
}
