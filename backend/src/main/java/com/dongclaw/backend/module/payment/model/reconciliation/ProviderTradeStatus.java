package com.dongclaw.backend.module.payment.model.reconciliation;

public record ProviderTradeStatus(
        boolean found,
        boolean paid,
        long amountFen,
        String providerOrderId,
        String resultCode) {
}
