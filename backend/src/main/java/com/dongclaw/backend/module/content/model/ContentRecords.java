package com.dongclaw.backend.module.content.model;

import java.time.OffsetDateTime;

public final class ContentRecords {

    private ContentRecords() {
    }

    public record LegalDocument(
            long id, String publicId, String documentKey, ContentEnums.LegalType documentType,
            String documentVersion, String title, String summary, String bodyHtml,
            boolean requiresReconfirmation, String minimumClientVersion,
            ContentEnums.Audience audience, ContentEnums.LegalStatus status,
            OffsetDateTime effectiveAt, OffsetDateTime publishedAt,
            OffsetDateTime supersededAt, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record RequiredAgreement(
            String documentKey, String title, String documentVersion,
            boolean requiresReconfirmation, long acceptedExactCount,
            long acceptedAnyCount) {
    }

    public record Announcement(
            long id, String publicId, ContentEnums.AnnouncementType announcementType,
            String title, String body, ContentEnums.Audience audience,
            boolean requiresAcknowledgement, String minimumClientVersion,
            OffsetDateTime displayStartsAt, OffsetDateTime displayEndsAt,
            long expectedReach, ContentEnums.AnnouncementStatus status,
            OffsetDateTime publishedAt, OffsetDateTime stoppedAt,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }
}
