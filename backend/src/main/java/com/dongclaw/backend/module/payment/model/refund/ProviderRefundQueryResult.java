package com.dongclaw.backend.module.payment.model.refund;

public record ProviderRefundQueryResult(
        ProviderRefundState state,
        String providerRefundId,
        String resultCode) {
}
