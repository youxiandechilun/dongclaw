package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.invoice.InvoiceStatus;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceType;

import java.time.OffsetDateTime;

public record AdminInvoiceRequestResponse(
        String requestId,
        String userId,
        String orderId,
        String orderNumber,
        String invoiceableAmount,
        InvoiceType invoiceType,
        String title,
        String taxNumber,
        String recipientEmail,
        OffsetDateTime requestedAt,
        InvoiceStatus status,
        String invoiceNumber,
        OffsetDateTime issuedAt,
        String reversalStatus,
        OffsetDateTime acceptedAt,
        String version) {
}
