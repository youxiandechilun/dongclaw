package com.dongclaw.backend.module.userauth.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompleteRegistrationRequest(
        @NotBlank @Size(max = 64) String nickname,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String avatarResourceId) {
}
