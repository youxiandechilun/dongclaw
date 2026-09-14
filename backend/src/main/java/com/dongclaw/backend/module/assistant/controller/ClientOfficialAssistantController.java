package com.dongclaw.backend.module.assistant.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.assistant.model.response.client.OfficialAssistantCatalogResponse;
import com.dongclaw.backend.module.assistant.service.manifest.OfficialAssistantManifestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/assistants/official")
public class ClientOfficialAssistantController {

    private final OfficialAssistantManifestService manifestService;

    public ClientOfficialAssistantController(OfficialAssistantManifestService manifestService) {
        this.manifestService = manifestService;
    }

    @GetMapping
    public ApiResponse<OfficialAssistantCatalogResponse> catalog() {
        return ApiResponse.success(manifestService.catalog());
    }
}
