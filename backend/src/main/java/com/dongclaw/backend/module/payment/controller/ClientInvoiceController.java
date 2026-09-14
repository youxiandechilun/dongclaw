package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.invoice.ClientInvoiceRequest;
import com.dongclaw.backend.module.payment.model.response.client.InvoiceRecordResponse;
import com.dongclaw.backend.module.payment.service.invoice.PaymentInvoiceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/points/invoice-requests")
public class ClientInvoiceController {

    private final PaymentInvoiceService invoiceService;

    public ClientInvoiceController(PaymentInvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InvoiceRecordResponse>> create(
            @Valid @RequestBody ClientInvoiceRequest request,
            @RequestHeader("X-Idempotency-Key") @Size(min = 8, max = 128) String idempotencyKey) {
        final InvoiceRecordResponse response = invoiceService.create(
                RequestContext.user(), request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }
}
