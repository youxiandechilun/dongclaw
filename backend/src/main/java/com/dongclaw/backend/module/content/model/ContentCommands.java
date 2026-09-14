package com.dongclaw.backend.module.content.model;

import java.time.OffsetDateTime;

public final class ContentCommands {

    private ContentCommands() {
    }

    public record CreateLegal(
            String publicId, String documentKey, ContentEnums.LegalType documentType,
            String documentVersion, String title, String summary, String bodyHtml,
            boolean requiresReconfirmation, String minimumClientVersion,
            ContentEnums.Audience audience, OffsetDateTime effectiveAt, long createdBy) {
    }

    public record CreateAnnouncement(
            String publicId, ContentEnums.AnnouncementType announcementType,
            String title, String body, ContentEnums.Audience audience,
            boolean requiresAcknowledgement, String minimumClientVersion,
            OffsetDateTime displayStartsAt, OffsetDateTime displayEndsAt, long createdBy) {
    }
}
