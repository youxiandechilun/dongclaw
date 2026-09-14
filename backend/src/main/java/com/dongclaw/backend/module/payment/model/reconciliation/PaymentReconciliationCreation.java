package com.dongclaw.backend.module.payment.model.reconciliation;

import java.time.LocalDate;

public record PaymentReconciliationCreation(
        String publicId,
        long channelId,
        long configurationId,
        LocalDate reconciliationDate,
        PaymentReconciliationStatus status,
        long requestedBy) {
}
