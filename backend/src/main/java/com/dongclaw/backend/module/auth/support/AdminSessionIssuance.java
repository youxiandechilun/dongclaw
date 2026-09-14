package com.dongclaw.backend.module.auth.support;

import com.dongclaw.backend.module.auth.model.response.AdminSessionResponse;

public record AdminSessionIssuance(
        AdminSessionResponse response,
        String refreshToken,
        String csrfToken) {
}
