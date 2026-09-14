package com.dongclaw.backend.module.content.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.content.service.LegalDocumentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/agreements")
public class ClientAgreementController {

    private static final String DOCUMENT_KEY_PATTERN = "[A-Z][A-Z0-9_]{2,63}";

    private final LegalDocumentService documentService;

    public ClientAgreementController(LegalDocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping("/required")
    public ApiResponse<List<ContentResponses.AgreementSummary>> required() {
        return ApiResponse.success(documentService.requiredAgreements(RequestContext.userOrNull()));
    }

    @GetMapping("/{documentKey}")
    public ApiResponse<ContentResponses.LegalDocument> document(
            @PathVariable @Pattern(regexp = DOCUMENT_KEY_PATTERN) String documentKey) {
        return ApiResponse.success(documentService.published(documentKey));
    }

    @PostMapping("/acceptances")
    public ApiResponse<Void> accept(
            @Valid @RequestBody ContentRequests.AcceptAgreements request) {
        documentService.accept(RequestContext.user(), request);
        return ApiResponse.success(null);
    }
}
