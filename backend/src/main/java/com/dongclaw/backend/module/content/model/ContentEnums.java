package com.dongclaw.backend.module.content.model;

public final class ContentEnums {

    private ContentEnums() {
    }

    public enum LegalType {
        USER_AGREEMENT, PRIVACY_POLICY, RECHARGE_REFUND_RULE
    }

    public enum Audience {
        ALL_USERS, NEW_USERS, EXISTING_USERS
    }

    public enum LegalStatus {
        DRAFT, READY_TO_PUBLISH, PUBLISHED, SUPERSEDED
    }

    public enum AnnouncementType {
        GENERAL, MAINTENANCE
    }

    public enum AnnouncementStatus {
        DRAFT, PUBLISHED, STOPPED
    }
}
