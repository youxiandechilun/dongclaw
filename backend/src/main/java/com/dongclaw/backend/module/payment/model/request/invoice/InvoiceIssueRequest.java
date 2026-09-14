package com.dongclaw.backend.module.payment.model.request.invoice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record InvoiceIssueRequest(
        @NotBlank @Size(max = 128) String invoiceNumber,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String fileResourceId,
        OffsetDateTime occurredAt) {
}
