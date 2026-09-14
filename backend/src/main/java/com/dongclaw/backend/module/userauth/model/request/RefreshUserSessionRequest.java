package com.dongclaw.backend.module.userauth.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshUserSessionRequest(
        @NotBlank @Size(max = 128) String refreshToken) {
}
