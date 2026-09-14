package com.dongclaw.backend.module.settings.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.settings.model.SettingsModels;
import com.dongclaw.backend.module.settings.service.ClientSettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/settings")
public class ClientSettingsController {

    private final ClientSettingsService settingsService;

    public ClientSettingsController(ClientSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/preferences")
    public ApiResponse<SettingsModels.Preferences> preferences() {
        return ApiResponse.success(settingsService.preferences(RequestContext.user()));
    }

    @PatchMapping("/preferences")
    public ApiResponse<SettingsModels.Preferences> updatePreferences(
            @Valid @RequestBody SettingsModels.UpdatePreferences request) {
        return ApiResponse.success(settingsService.updatePreferences(
                RequestContext.user(), request));
    }

    @GetMapping("/privacy")
    public ApiResponse<SettingsModels.PrivacyOptions> privacy() {
        return ApiResponse.success(settingsService.privacy(RequestContext.user()));
    }

    @GetMapping("/account-security")
    public ApiResponse<SettingsModels.AccountSecurity> accountSecurity() {
        return ApiResponse.success(settingsService.accountSecurity(RequestContext.user()));
    }

    @PatchMapping("/profile/avatar")
    public ApiResponse<SettingsModels.AccountSecurity> updateAvatar(
            @Valid @RequestBody SettingsModels.UpdateAvatar request) {
        return ApiResponse.success(settingsService.updateAvatar(RequestContext.user(), request));
    }

    @PatchMapping("/profile/phone")
    public ApiResponse<SettingsModels.AccountSecurity> updatePhone(
            @Valid @RequestBody SettingsModels.UpdatePhone request) {
        return ApiResponse.success(settingsService.updatePhone(RequestContext.user(), request));
    }

    @GetMapping("/temporary-storage")
    public ApiResponse<SettingsModels.TemporaryStorageUsage> temporaryStorage() {
        return ApiResponse.success(settingsService.temporaryStorage());
    }

    @PostMapping("/temporary-storage/clear")
    public ApiResponse<SettingsModels.ClearTemporaryFilesResult> clearTemporaryStorage(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        return ApiResponse.success(settingsService.clearTemporaryStorage());
    }

    @GetMapping("/safe-exit-precheck")
    public ApiResponse<SettingsModels.SafeExitPrecheck> safeExit() {
        return ApiResponse.success(settingsService.safeExit(RequestContext.user()));
    }

    @PostMapping("/personal-data-exports")
    public ApiResponse<Void> requestPersonalDataExport(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        settingsService.requestPersonalDataExport(RequestContext.user(), idempotencyKey);
        return ApiResponse.success(null);
    }
}
