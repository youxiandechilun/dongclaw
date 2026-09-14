package com.dongclaw.backend.module.avatar.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.avatar.model.response.ClientAvatarResponses;
import com.dongclaw.backend.module.avatar.service.AvatarLibraryService;
import com.dongclaw.backend.module.local.model.ClientLocalRequests;
import com.dongclaw.backend.module.local.service.ClientLocalCapabilityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/avatars")
public class ClientAvatarController {

    private final AvatarLibraryService libraryService;
    private final ClientLocalCapabilityService localCapabilityService;

    public ClientAvatarController(
            AvatarLibraryService libraryService,
            ClientLocalCapabilityService localCapabilityService) {
        this.libraryService = libraryService;
        this.localCapabilityService = localCapabilityService;
    }

    @GetMapping("/library")
    public ApiResponse<ClientAvatarResponses.Library> library(
            @RequestParam(required = false) @Pattern(regexp = "[0-9]+") String knownVersion) {
        return ApiResponse.success(libraryService.clientLibrary(knownVersion));
    }

    @PostMapping("/candidates")
    public ApiResponse<Void> candidates(
            @Valid @RequestBody ClientLocalRequests.AvatarCandidates request) {
        throw localCapabilityService.avatarGenerationUnavailable();
    }

    @PostMapping("/candidates/regenerate")
    public ApiResponse<Void> regenerate(
            @Valid @RequestBody ClientLocalRequests.AvatarCandidates request) {
        throw localCapabilityService.avatarGenerationUnavailable();
    }

}
