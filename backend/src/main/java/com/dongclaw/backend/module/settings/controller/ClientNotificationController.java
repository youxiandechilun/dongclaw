package com.dongclaw.backend.module.settings.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.settings.model.SettingsModels;
import com.dongclaw.backend.module.settings.service.ClientSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/client/v1/notifications")
public class ClientNotificationController {

    private final ClientSettingsService settingsService;

    public ClientNotificationController(ClientSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ApiResponse<List<SettingsModels.Notification>> notifications(
            @RequestParam(required = false) SettingsModels.NotificationCategory category) {
        return ApiResponse.success(settingsService.notifications(
                RequestContext.user(), category));
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> markAllRead() {
        settingsService.markAllNotificationsRead(RequestContext.user());
        return ApiResponse.success(null);
    }
}
