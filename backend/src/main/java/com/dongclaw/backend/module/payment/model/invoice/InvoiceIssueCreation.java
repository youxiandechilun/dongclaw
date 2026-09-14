package com.dongclaw.backend.module.payment.model.invoice;

import java.time.OffsetDateTime;

public record InvoiceIssueCreation(
        String publicId,
        long requestId,
        InvoiceIssueRecordType recordType,
        String invoiceNumber,
        String fileResourcePublicId,
        long operatorId,
        OffsetDateTime occurredAt) {
}
