package com.dongclaw.backend.module.supportrequest.model;

public final class ServiceRequestEnums {

    private ServiceRequestEnums() {
    }

    public enum Type {
        LOGIN_APPEAL, FREEZE_APPEAL, ACCOUNT_CANCELLATION,
        PERSONAL_DATA_ACCESS, PERSONAL_DATA_CORRECTION, PERSONAL_DATA_DELETION,
        PAYMENT_DISPUTE, REFUND_DISPUTE, POINT_DISPUTE, INVOICE_ISSUE,
        DEVICE_REBINDING, OTHER
    }

    public enum Source {
        CLIENT, ADMIN, SYSTEM, CUSTOMER_SERVICE
    }

    public enum Priority {
        LOW, NORMAL, HIGH, URGENT
    }

    public enum Status {
        SUBMITTED, ACCEPTED, PROCESSING, RESOLVED, REJECTED, CANCELLED
    }

    public enum RecordType {
        ACCEPTED, PROCESSING_NOTE, RESOLVED, REJECTED
    }

    public enum Resolution {
        RESOLVED, REJECTED
    }
}
