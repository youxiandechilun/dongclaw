package com.dongclaw.backend.module.payment.model.invoice;

import java.time.OffsetDateTime;

public record InvoiceRequestRecord(
        long id,
        String publicId,
        long userId,
        String userPublicId,
        long orderId,
        String orderPublicId,
        String orderNumber,
        InvoiceType invoiceType,
        String title,
        String taxNumber,
        String recipientEmail,
        long invoiceableAmountFen,
        InvoiceStatus status,
        String idempotencyKeyHash,
        Long acceptedBy,
        OffsetDateTime acceptedAt,
        String invoiceNumber,
        OffsetDateTime issuedAt,
        String reversalStatus,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
