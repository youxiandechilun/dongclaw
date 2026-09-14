package com.dongclaw.backend.module.content.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.content.service.AnnouncementService;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/boot")
public class ClientAnnouncementController {

    private static final String SEMVER =
            "(?:0|[1-9][0-9]*)\\.(?:0|[1-9][0-9]*)\\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z.-]+)?";

    private final AnnouncementService announcementService;

    public ClientAnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping("/announcements")
    public ApiResponse<List<ContentResponses.ClientAnnouncement>> active(
            @RequestHeader("X-Client-Version") @Pattern(regexp = SEMVER)
            String currentClientVersion) {
        return ApiResponse.success(announcementService.active(
                RequestContext.user(), currentClientVersion));
    }
}
