package com.dongclaw.backend.module.payment.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record RechargePackageCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,64}") String packageKey,
        @NotBlank @Size(max = 64) String title,
        @NotNull @Min(1) @Max(100_000_000) Long priceFen,
        @NotNull @Min(0) @Max(1_000_000_000) Long basePoints,
        @NotNull @Min(0) @Max(1_000_000_000) Long bonusPoints,
        boolean recommended,
        @Min(1) @Max(1_000_000) Integer purchaseLimitPerUser,
        OffsetDateTime effectiveAt,
        OffsetDateTime expiresAt) {
}
