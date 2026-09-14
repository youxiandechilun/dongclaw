package com.dongclaw.backend.module.avatar.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarResourceUpdateRequest;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import com.dongclaw.backend.module.avatar.support.AvatarContentResponseFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/admin/v1/avatar-library")
public class AdminAvatarLibraryController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AvatarResourceAdminService resourceService;

    public AdminAvatarLibraryController(AvatarResourceAdminService resourceService) {
        this.resourceService = resourceService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminAvatarResponses.Resource>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(resourceService.page(query));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AdminAvatarResponses.Resource>> upload(
            @RequestParam @NotBlank @Size(max = 100) String label,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int sortOrder,
            @RequestPart("file") MultipartFile file,
            HttpServletRequest servletRequest) {
        final AdminAvatarResponses.Resource response = resourceService.upload(
                label, sortOrder, file, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    @PatchMapping("/{avatarId}")
    public ApiResponse<AdminAvatarResponses.Resource> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String avatarId,
            @Valid @RequestBody AvatarResourceUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(resourceService.update(
                avatarId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @DeleteMapping("/{avatarId}")
    public ApiResponse<Void> delete(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String avatarId,
            HttpServletRequest servletRequest) {
        resourceService.delete(
                avatarId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ApiResponse.success(null);
    }

    @GetMapping("/{avatarId}/content")
    public ResponseEntity<byte[]> content(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String avatarId) {
        return AvatarContentResponseFactory.privateContent(resourceService.content(avatarId));
    }

}
