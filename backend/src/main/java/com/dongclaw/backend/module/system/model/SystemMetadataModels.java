package com.dongclaw.backend.module.system.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class SystemMetadataModels {

    private SystemMetadataModels() {
    }

    public record SettingRecord(
            long id, String publicId, String settingGroup, String settingKey,
            String valueText, String description, long updatedBy,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record Setting(
            String group, String key, String value, String description,
            OffsetDateTime updatedAt, String version) {
    }

    public record SettingMutation(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String group,
            @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_.-]{0,127}") String key,
            @NotNull @Size(max = 2000) String value,
            @NotBlank @Size(max = 500) String description,
            @NotBlank @Pattern(regexp = "[0-9]+") String version) {
    }

    public record UpdateSettings(
            @Valid @NotNull @Size(min = 1, max = 50)
            List<SettingMutation> settings) {
        public UpdateSettings {
            settings = settings == null ? null : List.copyOf(settings);
        }
    }

    public record CapabilityCounts(
            long userAuth, long aiService, long payment,
            long message, long chatChannel, long clientRelease,
            long skillMarketplace, long officialAssistant,
            long legalContent) {
    }

    public record Capability(
            String key, String label, boolean available, String unavailableReason) {
    }

    public record DictionaryEntry(String code, String label) {
    }

    public record Dictionary(String key, String label, List<DictionaryEntry> entries) {
        public Dictionary {
            entries = List.copyOf(entries);
        }
    }
}
