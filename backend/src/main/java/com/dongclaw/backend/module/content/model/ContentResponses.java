package com.dongclaw.backend.module.content.model;

import java.time.OffsetDateTime;
import java.util.List;

public final class ContentResponses {

    private ContentResponses() {
    }

    public record AdminLegal(
            String documentId, String documentKey, ContentEnums.LegalType type,
            String version, String title, String summary, String bodyHtml,
            OffsetDateTime effectiveAt, boolean requiresReconfirmation,
            String clientVersion, ContentEnums.LegalStatus status,
            ContentEnums.Audience audience, String lockVersion,
            OffsetDateTime publishedAt, OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record AgreementSummary(
            String documentKey, String title, String version, boolean required) {
    }

    public record LegalDocument(
            String documentKey, String title, String version,
            OffsetDateTime effectiveAt, String bodyHtml) {
    }

    public record AdminAnnouncement(
            String announcementId, ContentEnums.AnnouncementType type,
            String title, String body, ContentEnums.Audience audience,
            boolean requiresAcknowledgement, String minimumClientVersion,
            OffsetDateTime displayStartsAt, OffsetDateTime displayEndsAt,
            String expectedReach, ContentEnums.AnnouncementStatus status,
            OffsetDateTime publishedAt, OffsetDateTime stoppedAt,
            String lockVersion, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record ClientAnnouncement(
            String announcementId, String title, String body, OffsetDateTime publishedAt) {
    }

    public record AgreementList(List<AgreementSummary> items) {
        public AgreementList {
            items = List.copyOf(items);
        }
    }
}
