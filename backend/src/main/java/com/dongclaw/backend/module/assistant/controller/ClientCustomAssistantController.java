package com.dongclaw.backend.module.assistant.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.assistant.model.request.custom.AssistantNameCheckRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.AssistantWizardReplyRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.CreateCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.DeleteCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.UpdateRoleInstructionRequest;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantResponses;
import com.dongclaw.backend.module.assistant.model.response.custom.AssistantWizardResponse;
import com.dongclaw.backend.module.assistant.service.custom.AssistantNameService;
import com.dongclaw.backend.module.assistant.service.custom.AssistantWizardService;
import com.dongclaw.backend.module.assistant.service.custom.CustomAssistantService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/assistants")
public class ClientCustomAssistantController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final CustomAssistantService assistantService;
    private final AssistantNameService nameService;
    private final AssistantWizardService wizardService;

    public ClientCustomAssistantController(
            CustomAssistantService assistantService,
            AssistantNameService nameService,
            AssistantWizardService wizardService) {
        this.assistantService = assistantService;
        this.nameService = nameService;
        this.wizardService = wizardService;
    }

    @GetMapping("/custom")
    public ApiResponse<List<CustomAssistantResponses.Summary>> list() {
        return ApiResponse.success(assistantService.list(RequestContext.user()));
    }

    @PostMapping("/custom")
    public ResponseEntity<ApiResponse<CustomAssistantResponses.Summary>> create(
            @Valid @RequestBody CreateCustomAssistantRequest request,
            @RequestHeader("Idempotency-Key")
            @NotBlank @Size(max = 128) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                assistantService.create(RequestContext.user(), request, idempotencyKey)));
    }

    @GetMapping("/custom/{assistantId}")
    public ApiResponse<CustomAssistantResponses.Summary> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId) {
        return ApiResponse.success(
                assistantService.detail(RequestContext.user(), assistantId));
    }

    @DeleteMapping("/custom/{assistantId}")
    public ApiResponse<Void> delete(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @Valid @RequestBody DeleteCustomAssistantRequest request) {
        assistantService.delete(RequestContext.user(), assistantId, request);
        return ApiResponse.success(null);
    }

    @GetMapping("/custom/{assistantId}/role-instruction")
    public ApiResponse<CustomAssistantResponses.RoleInstruction> roleInstruction(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId) {
        return ApiResponse.success(
                assistantService.role(RequestContext.user(), assistantId));
    }

    @PatchMapping("/custom/{assistantId}/role-instruction")
    public ApiResponse<CustomAssistantResponses.RoleInstruction> updateRoleInstruction(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @Valid @RequestBody UpdateRoleInstructionRequest request) {
        return ApiResponse.success(assistantService.updateRole(
                RequestContext.user(), assistantId, request));
    }

    @PostMapping("/name-check")
    public ApiResponse<CustomAssistantResponses.NameCheck> checkName(
            @Valid @RequestBody AssistantNameCheckRequest request) {
        return ApiResponse.success(nameService.check(
                RequestContext.user().userId(), request.name()));
    }

    @PostMapping("/wizard/sessions")
    public ResponseEntity<ApiResponse<AssistantWizardResponse>> startWizard() {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                wizardService.start(RequestContext.user())));
    }

    @GetMapping("/wizard/sessions/{wizardSessionId}")
    public ApiResponse<AssistantWizardResponse> wizard(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String wizardSessionId) {
        return ApiResponse.success(
                wizardService.get(RequestContext.user(), wizardSessionId));
    }

    @PostMapping("/wizard/sessions/{wizardSessionId}/turns")
    public ApiResponse<AssistantWizardResponse> replyToWizard(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String wizardSessionId,
            @Valid @RequestBody AssistantWizardReplyRequest request) {
        return ApiResponse.success(wizardService.reply(
                RequestContext.user(), wizardSessionId, request));
    }
}
