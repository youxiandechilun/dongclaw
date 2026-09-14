package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.request.invoice.InvoiceIssueRequest;
import com.dongclaw.backend.module.payment.model.response.admin.AdminInvoiceRequestResponse;
import com.dongclaw.backend.module.payment.service.invoice.PaymentInvoiceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/invoice-requests")
public class AdminInvoiceController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentInvoiceService invoiceService;

    public AdminInvoiceController(PaymentInvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminInvoiceRequestResponse>> page(
            @Valid PaymentAdminPageQuery query) {
        return ApiResponse.success(invoiceService.page(query));
    }

    @GetMapping("/{requestId}")
    public ApiResponse<AdminInvoiceRequestResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId) {
        return ApiResponse.success(invoiceService.detail(requestId));
    }

    @PostMapping("/{requestId}/accept")
    public ApiResponse<AdminInvoiceRequestResponse> accept(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            HttpServletRequest request) {
        return ApiResponse.success(invoiceService.accept(
                requestId, RequestContext.administrator(), request.getRemoteAddr()));
    }

    @PostMapping("/{requestId}/issue-records")
    public ApiResponse<AdminInvoiceRequestResponse> issue(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            @Valid @RequestBody InvoiceIssueRequest body,
            HttpServletRequest request) {
        return ApiResponse.success(invoiceService.issue(
                requestId, body, RequestContext.administrator(), request.getRemoteAddr()));
    }

    @PostMapping("/{requestId}/reversal-records")
    public ApiResponse<AdminInvoiceRequestResponse> reverse(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String requestId,
            @Valid @RequestBody InvoiceIssueRequest body,
            HttpServletRequest request) {
        return ApiResponse.success(invoiceService.reverse(
                requestId, body, RequestContext.administrator(), request.getRemoteAddr()));
    }
}
