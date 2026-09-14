package com.dongclaw.backend.module.assistant.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantOrderUpdateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest;
import com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantImportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/admin/v1/official-assistants")
public class OfficialAssistantController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final OfficialAssistantService assistantService;
    private final OfficialAssistantImportService importService;

    public OfficialAssistantController(
            OfficialAssistantService assistantService,
            OfficialAssistantImportService importService) {
        this.assistantService = assistantService;
        this.importService = importService;
    }

    @GetMapping
    public ApiResponse<PageResult<OfficialAssistantResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(assistantService.page(query));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<OfficialAssistantResponse>> importDraft(
            @RequestPart("sceneCode") @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String sceneCode,
            @RequestPart("billingRuleKey") @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String billingRuleKey,
            @RequestPart("sortOrder") @Pattern(regexp = "(?:[0-9]{1,4}|10000)") String sortOrder,
            @RequestPart("skillFiles") List<MultipartFile> skillFiles,
            @RequestPart("avatar") MultipartFile avatar,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                importService.importDraft(
                        sceneCode, billingRuleKey, Integer.parseInt(sortOrder), skillFiles, avatar,
                        RequestContext.administrator(), ClientIpResolver.resolve(servletRequest))));
    }

    @GetMapping("/{assistantId}")
    public ApiResponse<OfficialAssistantResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId) {
        return ApiResponse.success(assistantService.detail(assistantId));
    }

    @PatchMapping("/{assistantId}")
    public ApiResponse<OfficialAssistantResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @Valid @RequestBody OfficialAssistantUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(assistantService.update(
                assistantId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{assistantId}/publish")
    public ApiResponse<OfficialAssistantResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(assistantService.publish(
                assistantId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping(value = "/{assistantId}/avatar",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<OfficialAssistantResponse> uploadAvatar(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @RequestParam @Min(0) long version,
            @RequestPart("file") MultipartFile file,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(assistantService.uploadAvatar(
                assistantId, version, file, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping(value = "/{assistantId}/skills",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<OfficialAssistantResponse> replaceSkills(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @RequestParam @Min(0) long version,
            @RequestPart("skillFiles") List<MultipartFile> skillFiles,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(importService.replaceSkills(
                assistantId, version, skillFiles, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PatchMapping("/order")
    public ApiResponse<List<OfficialAssistantResponse>> updateOrder(
            @Valid @RequestBody OfficialAssistantOrderUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(assistantService.updateOrder(
                request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
