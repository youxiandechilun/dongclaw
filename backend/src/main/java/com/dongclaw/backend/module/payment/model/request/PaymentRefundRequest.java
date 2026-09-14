package com.dongclaw.backend.module.payment.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentRefundRequest(
        @NotBlank @Size(max = 255) String reason) {
}
