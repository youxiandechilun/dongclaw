package com.dongclaw.backend.module.payment.provider;

public record PaymentValidationResult(
        boolean valid,
        String providerCode,
        String message) {
}
