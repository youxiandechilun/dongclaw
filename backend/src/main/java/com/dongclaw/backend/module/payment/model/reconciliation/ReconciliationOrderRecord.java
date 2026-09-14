package com.dongclaw.backend.module.payment.model.reconciliation;

public record ReconciliationOrderRecord(
        String orderNumber,
        long amountFen,
        String providerOrderId) {
}
