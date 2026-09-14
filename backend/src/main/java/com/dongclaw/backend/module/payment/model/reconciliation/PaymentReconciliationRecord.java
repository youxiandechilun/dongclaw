package com.dongclaw.backend.module.payment.model.reconciliation;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record PaymentReconciliationRecord(
        long id,
        String publicId,
        long channelId,
        PaymentChannelCode channelCode,
        long configurationId,
        String configurationPublicId,
        LocalDate reconciliationDate,
        PaymentReconciliationStatus status,
        Long providerRecordCount,
        Long localRecordCount,
        Long mismatchCount,
        Long providerTotalFen,
        Long localTotalFen,
        String resultCode,
        String resultMessage,
        long requestedBy,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
