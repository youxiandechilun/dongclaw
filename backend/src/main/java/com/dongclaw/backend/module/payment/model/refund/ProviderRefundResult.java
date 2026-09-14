package com.dongclaw.backend.module.payment.model.refund;

public record ProviderRefundResult(
        boolean accepted,
        boolean completed,
        String providerRefundId,
        String resultCode,
        String resultMessage) {
}
