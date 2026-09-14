package com.dongclaw.backend.module.security.model.enums;

public final class SecurityEventEnums {

    private SecurityEventEnums() {
    }

    public enum PrincipalType {
        ADMINISTRATOR,
        USER
    }

    public enum AuthenticationMethod {
        ADMIN_PASSWORD,
        PHONE_VERIFICATION_CODE,
        WECHAT_QR_CODE
    }

    public enum LoginOutcome {
        SUCCESS,
        FAILURE,
        BLOCKED
    }

    public enum RiskEventType {
        ADMIN_IP_RATE_LIMIT,
        VERIFICATION_RATE_LIMIT,
        VERIFICATION_LOCKED,
        DEVICE_BINDING_CONFLICT,
        PAYMENT_CALLBACK_INVALID,
        PAYMENT_AMOUNT_ALERT,
        REFUND_AMOUNT_ALERT
    }

    public enum RiskEventStatus {
        OPEN,
        RESOLVED,
        IGNORED
    }
}
