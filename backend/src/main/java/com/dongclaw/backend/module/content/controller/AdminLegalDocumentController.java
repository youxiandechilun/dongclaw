package com.dongclaw.backend.module.content.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.content.service.LegalDocumentService;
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
@RequestMapping("/api/admin/v1/legal-documents")
public class AdminLegalDocumentController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final LegalDocumentService documentService;

    public AdminLegalDocumentController(LegalDocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public ApiResponse<PageResult<ContentResponses.AdminLegal>> page(@Valid PageQuery query) {
        return ApiResponse.success(documentService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ContentResponses.AdminLegal>> create(
            @Valid @RequestBody ContentRequests.CreateLegal request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                documentService.create(request, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @GetMapping("/{documentId}")
    public ApiResponse<ContentResponses.AdminLegal> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String documentId) {
        return ApiResponse.success(documentService.detail(documentId));
    }

    @PatchMapping("/{documentId}")
    public ApiResponse<ContentResponses.AdminLegal> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String documentId,
            @Valid @RequestBody ContentRequests.UpdateLegal request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(documentService.update(
                documentId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{documentId}/publish")
    public ApiResponse<ContentResponses.AdminLegal> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String documentId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(documentService.publish(
                documentId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
