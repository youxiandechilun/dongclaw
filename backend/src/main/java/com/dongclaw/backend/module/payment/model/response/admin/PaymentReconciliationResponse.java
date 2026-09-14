package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record PaymentReconciliationResponse(
        String reconciliationId,
        PaymentChannelCode channelCode,
        String configurationId,
        LocalDate date,
        PaymentReconciliationStatus status,
        String providerRecordCount,
        String localRecordCount,
        String mismatchCount,
        String providerTotalFen,
        String localTotalFen,
        String resultCode,
        String resultMessage,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        OffsetDateTime createdAt) {
}
