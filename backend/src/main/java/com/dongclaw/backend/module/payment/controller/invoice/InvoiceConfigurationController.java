package com.dongclaw.backend.module.payment.controller.invoice;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels;
import com.dongclaw.backend.module.payment.service.invoice.InvoiceConfigurationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/invoice-configurations")
public class InvoiceConfigurationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final InvoiceConfigurationService service;

    public InvoiceConfigurationController(InvoiceConfigurationService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResult<InvoiceConfigurationModels.Response>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(service.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InvoiceConfigurationModels.Response>> create(
            @Valid @RequestBody InvoiceConfigurationModels.Create request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(
                        request,
                        RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @PatchMapping("/{configId}")
    public ApiResponse<InvoiceConfigurationModels.Response> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configId,
            @Valid @RequestBody InvoiceConfigurationModels.Update request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(service.update(
                configId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configId}/validate")
    public ApiResponse<InvoiceConfigurationModels.Response> validate(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(service.validate(
                configId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configId}/publish")
    public ApiResponse<InvoiceConfigurationModels.Response> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(service.publish(
                configId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
