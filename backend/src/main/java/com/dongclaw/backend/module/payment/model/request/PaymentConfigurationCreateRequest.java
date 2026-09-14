package com.dongclaw.backend.module.payment.model.request;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record PaymentConfigurationCreateRequest(
        @NotNull PaymentChannelCode channelCode,
        @NotNull PaymentEnvironment environment,
        @NotBlank @Size(max = 128) String appId,
        @Size(max = 128) String merchantId,
        @Size(max = 128) String merchantSerialNumber,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String privateKeyCredentialId,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String apiSecretCredentialId,
        @NotBlank @Size(max = 16_384) String providerPublicKey,
        @NotBlank @Size(max = 1024) String notifyUri,
        boolean createOrderEnabled,
        boolean refundEnabled,
        OffsetDateTime certificateExpiresAt) {
}
