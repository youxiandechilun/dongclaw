package com.dongclaw.backend.module.local.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.local.model.ClientLocalRequests;
import com.dongclaw.backend.module.local.service.ClientLocalCapabilityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/client/v1")
public class ClientLocalFileController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ClientLocalCapabilityService capabilityService;

    public ClientLocalFileController(ClientLocalCapabilityService capabilityService) {
        this.capabilityService = capabilityService;
    }

    @GetMapping("/sessions/{sessionId}/materials")
    public ApiResponse<Void> materials(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        throw capabilityService.localFileUnavailable();
    }

    @PostMapping(
            value = "/sessions/{sessionId}/materials",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> uploadMaterial(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @RequestPart("file") MultipartFile file) {
        throw capabilityService.localFileUnavailable();
    }

    @DeleteMapping("/sessions/{sessionId}/materials/{materialId}")
    public ApiResponse<Void> removeMaterial(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String materialId) {
        throw capabilityService.localFileUnavailable();
    }

    @GetMapping("/results")
    public ApiResponse<Void> results(@Valid ClientLocalRequests.ResultQuery query) {
        throw capabilityService.localFileUnavailable();
    }

    @GetMapping("/results/{fileId}")
    public ApiResponse<Void> result(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String fileId) {
        throw capabilityService.localFileUnavailable();
    }

    @GetMapping("/results/{fileId}/preview")
    public ApiResponse<Void> preview(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String fileId) {
        throw capabilityService.localFileUnavailable();
    }

    @GetMapping("/results/{fileId}/download")
    public ApiResponse<Void> download(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String fileId) {
        throw capabilityService.localFileUnavailable();
    }

    @PostMapping("/results/references")
    public ApiResponse<Void> reference(
            @Valid @RequestBody ClientLocalRequests.ReferenceResult request) {
        throw capabilityService.localFileUnavailable();
    }

    @DeleteMapping("/results/{fileId}")
    public ApiResponse<Void> removeResult(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String fileId) {
        throw capabilityService.localFileUnavailable();
    }
}
