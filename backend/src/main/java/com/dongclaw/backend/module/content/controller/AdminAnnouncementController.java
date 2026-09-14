package com.dongclaw.backend.module.content.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.content.service.AnnouncementService;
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
@RequestMapping("/api/admin/v1/announcements")
public class AdminAnnouncementController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AnnouncementService announcementService;

    public AdminAnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping
    public ApiResponse<PageResult<ContentResponses.AdminAnnouncement>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(announcementService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ContentResponses.AdminAnnouncement>> create(
            @Valid @RequestBody ContentRequests.CreateAnnouncement request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                announcementService.create(request, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @GetMapping("/{announcementId}")
    public ApiResponse<ContentResponses.AdminAnnouncement> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String announcementId) {
        return ApiResponse.success(announcementService.detail(announcementId));
    }

    @PatchMapping("/{announcementId}")
    public ApiResponse<ContentResponses.AdminAnnouncement> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String announcementId,
            @Valid @RequestBody ContentRequests.UpdateAnnouncement request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(announcementService.update(
                announcementId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{announcementId}/publish")
    public ApiResponse<ContentResponses.AdminAnnouncement> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String announcementId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(announcementService.publish(
                announcementId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{announcementId}/stop")
    public ApiResponse<ContentResponses.AdminAnnouncement> stop(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String announcementId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(announcementService.stop(
                announcementId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
