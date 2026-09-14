package com.dongclaw.backend.module.payment.model.invoice;

public record InvoiceRequestCreation(
        String publicId,
        long userId,
        long orderId,
        InvoiceType invoiceType,
        String title,
        String taxNumber,
        String recipientEmail,
        long invoiceableAmountFen,
        InvoiceStatus status,
        String idempotencyKeyHash) {
}
