package com.dongclaw.backend.module.assistant.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.assistant.model.response.manifest.OfficialAssistantManifestResponse;
import com.dongclaw.backend.module.assistant.service.manifest.OfficialAssistantManifestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/official-assistants/manifest")
public class OfficialAssistantManifestController {

    private final OfficialAssistantManifestService manifestService;

    public OfficialAssistantManifestController(OfficialAssistantManifestService manifestService) {
        this.manifestService = manifestService;
    }

    @GetMapping
    public ApiResponse<OfficialAssistantManifestResponse> active() {
        return ApiResponse.success(manifestService.active());
    }

    @PostMapping("/publish")
    public ApiResponse<OfficialAssistantManifestResponse> publish(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            HttpServletRequest request) {
        return ApiResponse.success(manifestService.publish(
                idempotencyKey, RequestContext.administrator(),
                ClientIpResolver.resolve(request)));
    }

    @PostMapping("/rollback")
    public ApiResponse<OfficialAssistantManifestResponse> rollback(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            HttpServletRequest request) {
        return ApiResponse.success(manifestService.rollback(
                idempotencyKey, RequestContext.administrator(),
                ClientIpResolver.resolve(request)));
    }
}
