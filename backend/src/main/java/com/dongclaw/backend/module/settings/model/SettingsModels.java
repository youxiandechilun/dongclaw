package com.dongclaw.backend.module.settings.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class SettingsModels {

    private SettingsModels() {
    }

    public enum InterfaceScale {
        SMALL, MEDIUM, LARGE
    }

    public enum NotificationCategory {
        TASK, ACCOUNT, ANNOUNCEMENT
    }

    public record PreferenceRecord(
            long id, String publicId, long userId, String language,
            boolean autoDetectDeviceOnStartup, boolean launchOnSystemStartup,
            boolean notificationsEnabled, String defaultDeliveryFormat,
            InterfaceScale interfaceScale, boolean assistantTreeAccordion,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record Preferences(
            String language, boolean autoDetectDeviceOnStartup,
            boolean launchOnSystemStartup, boolean notificationsEnabled,
            String defaultDeliveryFormat, InterfaceScale interfaceScale,
            boolean assistantTreeAccordion, String version) {
    }

    public record UpdatePreferences(
            @NotBlank @Size(max = 16) @Pattern(regexp = "[a-z]{2}(?:-[A-Z]{2})?")
            String language,
            boolean autoDetectDeviceOnStartup,
            boolean launchOnSystemStartup,
            boolean notificationsEnabled,
            @NotBlank @Pattern(regexp = "ORIGINAL|WORD|EXCEL|PPT|PDF")
            String defaultDeliveryFormat,
            @NotNull InterfaceScale interfaceScale,
            boolean assistantTreeAccordion,
            @NotBlank @Pattern(regexp = "[0-9]+") String version) {
    }

    public record AccountSecurityRecord(
            String nickname, String phone, String avatarResourcePublicId,
            boolean wechatBound, String wechatMaskedNickname,
            String cancellationRequestId) {
    }

    public record AccountSecurity(
            String nickname, String avatarUrl, String maskedPhoneNumber,
            boolean wechatBound, String wechatMaskedNickname,
            String cancellationRequestId) {
    }

    public record UpdateAvatar(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}")
            String avatarResourceId) {
    }

    public record UpdatePhone(
            @NotBlank @Pattern(regexp = "1[3-9][0-9]{9}") String phoneNumber,
            @NotBlank @Pattern(regexp = "[0-9]{4,8}") String verificationCode) {
    }

    public record DocumentLink(String key, String label, String url) {
    }

    public record BoundaryNote(String title, List<String> lines) {
        public BoundaryNote {
            lines = List.copyOf(lines);
        }
    }

    public record PrivacyOptions(
            boolean personalDataExportAvailable,
            boolean accountCancellationAvailable,
            String cancellationBlockedReason,
            List<DocumentLink> documents,
            List<BoundaryNote> boundaryNotes) {
        public PrivacyOptions {
            documents = List.copyOf(documents);
            boundaryNotes = List.copyOf(boundaryNotes);
        }
    }

    public record NotificationRecord(
            String publicId, NotificationCategory category,
            String title, String body, OffsetDateTime readAt,
            OffsetDateTime createdAt, String targetSessionPublicId,
            String targetTaskPublicId) {
    }

    public record NotificationCreation(
            String publicId, long userId, NotificationCategory category,
            String title, String body, Long targetSessionId, Long targetTaskId) {
    }

    public record Notification(
            String notificationId, NotificationCategory category,
            String title, String body, boolean read,
            OffsetDateTime createdAt, String targetSessionId,
            String targetTaskId) {
    }

    public record SafeExitCounts(long pendingWriteCount, long runningTaskCount) {
    }

    public record SafeExitPrecheck(
            boolean writing, int pendingWriteCount, int runningTaskCount,
            boolean canExitSafely, String blockingReason) {
    }

    public record TemporaryStorageUsage(String temporaryBytes, String resultDirectoryPath) {
    }

    public record ClearTemporaryFilesResult(String freedBytes, OffsetDateTime clearedAt) {
    }
}
