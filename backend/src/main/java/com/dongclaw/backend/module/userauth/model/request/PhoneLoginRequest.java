package com.dongclaw.backend.module.userauth.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PhoneLoginRequest(
        @NotBlank @Pattern(regexp = "1[3-9][0-9]{9}") String phoneNumber,
        @NotBlank @Pattern(regexp = "[0-9]{4,8}") String verificationCode,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 129) String> acceptedAgreementVersions) {

    public PhoneLoginRequest {
        acceptedAgreementVersions = acceptedAgreementVersions == null
                ? null
                : List.copyOf(acceptedAgreementVersions);
    }
}
