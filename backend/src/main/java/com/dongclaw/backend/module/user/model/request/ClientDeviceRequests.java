package com.dongclaw.backend.module.user.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ClientDeviceRequests {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private ClientDeviceRequests() {
    }

    public record Bind(
            @NotBlank @Size(min = 16, max = 512) String deviceFingerprint,
            boolean freezeExistingBinding) {

        public Bind {
            deviceFingerprint = deviceFingerprint == null
                    ? null : deviceFingerprint.strip();
        }
    }

    public record Unbind(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String bindingId,
            @NotBlank @Size(max = 255) String reason) {

        public Unbind {
            reason = reason == null ? null : reason.strip();
        }
    }
}
