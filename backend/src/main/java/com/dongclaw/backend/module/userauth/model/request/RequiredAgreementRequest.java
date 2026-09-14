package com.dongclaw.backend.module.userauth.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RequiredAgreementRequest(
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,64}") String documentKey,
        @NotBlank @Size(max = 64) String documentVersion) {
}
