package com.dongclaw.backend.module.payment.model.request.invoice;

import com.dongclaw.backend.module.payment.model.invoice.InvoiceType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientInvoiceRequest(
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String orderId,
        @NotNull InvoiceType invoiceType,
        @NotBlank @Size(max = 128) String title,
        @Size(max = 64) String taxNumber,
        @NotBlank @Email @Size(max = 254) String email) {
}
