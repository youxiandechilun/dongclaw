package com.dongclaw.backend.module.payment.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateRechargeOrderRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String packageId,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String channelId) {
}
