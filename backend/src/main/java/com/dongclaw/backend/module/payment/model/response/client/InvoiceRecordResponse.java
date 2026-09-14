package com.dongclaw.backend.module.payment.model.response.client;

import com.dongclaw.backend.module.payment.model.invoice.InvoiceStatus;

import java.time.OffsetDateTime;

public record InvoiceRecordResponse(
        String invoiceRequestId,
        String orderNumber,
        InvoiceStatus status,
        String invoiceNumber,
        OffsetDateTime issuedAt) {
}
