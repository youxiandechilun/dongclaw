package com.dongclaw.backend.module.content.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class ContentRequests {

    private static final String SEMVER =
            "(?:0|[1-9][0-9]*)\\.(?:0|[1-9][0-9]*)\\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z.-]+)?";

    private ContentRequests() {
    }

    public record CreateLegal(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String documentKey,
            @NotNull ContentEnums.LegalType type,
            @NotBlank @Size(max = 64) String version,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 1000) String summary,
            @NotBlank @Size(max = 200000) String bodyHtml,
            boolean requiresReconfirmation,
            @Pattern(regexp = SEMVER) String minimumClientVersion,
            @NotNull ContentEnums.Audience audience,
            @NotNull OffsetDateTime effectiveAt) {
    }

    public record UpdateLegal(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 1000) String summary,
            @NotBlank @Size(max = 200000) String bodyHtml,
            boolean requiresReconfirmation,
            @Pattern(regexp = SEMVER) String minimumClientVersion,
            @NotNull ContentEnums.Audience audience,
            @NotNull OffsetDateTime effectiveAt,
            @NotBlank @Pattern(regexp = "[0-9]+") String lockVersion) {
    }

    public record CreateAnnouncement(
            @NotNull ContentEnums.AnnouncementType type,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String body,
            @NotNull ContentEnums.Audience audience,
            boolean requiresAcknowledgement,
            @Pattern(regexp = SEMVER) String minimumClientVersion,
            @NotNull OffsetDateTime displayStartsAt,
            OffsetDateTime displayEndsAt) {
    }

    public record UpdateAnnouncement(
            @NotNull ContentEnums.AnnouncementType type,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String body,
            @NotNull ContentEnums.Audience audience,
            boolean requiresAcknowledgement,
            @Pattern(regexp = SEMVER) String minimumClientVersion,
            @NotNull OffsetDateTime displayStartsAt,
            OffsetDateTime displayEndsAt,
            @NotBlank @Pattern(regexp = "[0-9]+") String lockVersion) {
    }

    public record AcceptAgreements(
            @NotEmpty @Size(max = 10) List<@Valid Acceptance> acceptances) {

        public AcceptAgreements {
            acceptances = acceptances == null ? null : List.copyOf(acceptances);
        }
    }

    public record Acceptance(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String documentKey,
            @NotBlank @Size(max = 64) String version) {
    }
}
