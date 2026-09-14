package com.dongclaw.backend.module.skill.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.skill.model.query.ClientSkillQuery;
import com.dongclaw.backend.module.skill.model.request.client.SkillInstallRequests;
import com.dongclaw.backend.module.skill.model.response.ClientSkillResponses;
import com.dongclaw.backend.module.skill.service.client.SkillCatalogService;
import com.dongclaw.backend.module.skill.service.client.SkillInstallationQueryService;
import com.dongclaw.backend.module.skill.service.client.SkillInstallationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/skills")
public class ClientSkillController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SkillCatalogService catalogService;
    private final SkillInstallationQueryService queryService;
    private final SkillInstallationService installationService;

    public ClientSkillController(
            SkillCatalogService catalogService,
            SkillInstallationQueryService queryService,
            SkillInstallationService installationService) {
        this.catalogService = catalogService;
        this.queryService = queryService;
        this.installationService = installationService;
    }

    @GetMapping("/categories")
    public ApiResponse<ClientSkillResponses.CategoryCatalog> categories() {
        return ApiResponse.success(catalogService.categories(RequestContext.user().userId()));
    }

    @GetMapping
    public ApiResponse<PageResult<ClientSkillResponses.Summary>> page(
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(required = false) @Pattern(regexp = PUBLIC_ID_PATTERN) String categoryId,
            @RequestParam(defaultValue = "ALL") String pricing,
            @RequestParam(defaultValue = "false") boolean compatibleOnly) {
        return ApiResponse.success(catalogService.page(new ClientSkillQuery(
                RequestContext.user().userId(), pageNo, pageSize, keyword,
                categoryId, pricing, compatibleOnly)));
    }

    @GetMapping("/{skillId}")
    public ApiResponse<ClientSkillResponses.Detail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String skillId) {
        return ApiResponse.success(catalogService.detail(
                RequestContext.user().userId(), skillId));
    }

    @GetMapping("/install-targets")
    public ApiResponse<List<ClientSkillResponses.InstallTarget>> targets(
            @RequestParam @Pattern(regexp = PUBLIC_ID_PATTERN) String skillId) {
        return ApiResponse.success(queryService.targets(
                RequestContext.user().userId(), skillId));
    }

    @PostMapping("/install-check")
    public ApiResponse<ClientSkillResponses.InstallCheckResult> check(
            @Valid @RequestBody SkillInstallRequests.Targets request) {
        return ApiResponse.success(queryService.check(
                RequestContext.user().userId(), request));
    }

    @PostMapping("/installations")
    public ResponseEntity<ApiResponse<ClientSkillResponses.InstallationCreated>> install(
            @Valid @RequestBody SkillInstallRequests.Targets request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                installationService.install(
                        RequestContext.user().userId(), request, idempotencyKey)));
    }

    @GetMapping("/installations/{installationId}")
    public ApiResponse<ClientSkillResponses.InstallPoll> progress(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId) {
        return ApiResponse.success(queryService.progress(
                RequestContext.user().userId(), installationId));
    }

    @GetMapping("/installations/{installationId}/package")
    public ResponseEntity<byte[]> packageContent(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId) {
        final ClientSkillResponses.PackageContent content = queryService.packageContent(
                RequestContext.user().userId(), installationId);
        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(content.mediaType()));
        headers.setContentLength(content.content().length);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(content.fileName(), StandardCharsets.UTF_8).build());
        headers.set("X-Content-SHA256", content.sha256());
        return new ResponseEntity<>(content.content(), headers, HttpStatus.OK);
    }

    @PostMapping("/installations/{installationId}/complete")
    public ApiResponse<Void> complete(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId,
            @Valid @RequestBody SkillInstallRequests.Complete request) {
        installationService.complete(
                RequestContext.user().userId(), installationId, request);
        return ApiResponse.success(null);
    }

    @PostMapping("/installations/{installationId}/cancel")
    public ApiResponse<Void> cancel(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId) {
        installationService.cancel(RequestContext.user().userId(), installationId);
        return ApiResponse.success(null);
    }

    @GetMapping("/installed")
    public ApiResponse<List<ClientSkillResponses.InstalledGroup>> installed() {
        return ApiResponse.success(queryService.installed(RequestContext.user().userId()));
    }

    @PatchMapping("/installed/{installationId}/enabled")
    public ApiResponse<Void> toggle(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId,
            @Valid @RequestBody SkillInstallRequests.Toggle request) {
        requireMatchingId(installationId, request.installationId());
        installationService.toggle(
                RequestContext.user().userId(), installationId, request.enabled());
        return ApiResponse.success(null);
    }

    @PostMapping("/installed/{installationId}/update")
    public ApiResponse<ClientSkillResponses.UpdateStarted> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId,
            @Valid @RequestBody SkillInstallRequests.InstallationReference request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        requireMatchingId(installationId, request.installationId());
        return ApiResponse.success(installationService.update(
                RequestContext.user().userId(), installationId, idempotencyKey));
    }

    @PostMapping("/installed/update-all")
    public ApiResponse<ClientSkillResponses.UpdateStarted> updateAll(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64)
            String idempotencyKey) {
        return ApiResponse.success(installationService.updateAll(
                RequestContext.user().userId(), idempotencyKey));
    }

    @DeleteMapping("/installed/{installationId}")
    public ApiResponse<Void> uninstall(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String installationId) {
        installationService.uninstall(RequestContext.user().userId(), installationId);
        return ApiResponse.success(null);
    }

    @GetMapping("/update-check")
    public ApiResponse<ClientSkillResponses.UpdateCheck> updateCheck() {
        return ApiResponse.success(queryService.updateCheck(
                RequestContext.user().userId()));
    }

    private void requireMatchingId(String pathId, String bodyId) {
        if (!pathId.equals(bodyId)) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "路径安装编号与请求体不一致");
        }
    }
}
